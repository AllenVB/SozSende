import { useQueryClient } from '@tanstack/react-query';
import * as AppleAuthentication from 'expo-apple-authentication';
import { useEffect, useState } from 'react';
import { StyleSheet } from 'react-native';
import { requestEmailCode, signInWithApple, verifyEmailCode } from '../api/account';
import { ApiError } from '../api/client';
import type { TokenPair } from '../api/types';
import { Body, Button, Card, Field, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { signInIntroText } from '../lib/deviceText';
import { goBack } from '../lib/navigation';
import { useSession } from '../state/session';
import { useUploads } from '../state/uploads';

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function errorText(e: unknown): string {
  const code = e instanceof ApiError ? e.problem?.code : undefined;
  return (code && tr.errors[code]) || tr.common.error;
}

/** Sign in with Apple or an e-mail code; the guest's attempts move to the account (SPEC 3, 10). */
export default function SignInScreen() {
  const signedIn = useSession((s) => s.signedIn);
  const flush = useUploads((s) => s.flush);
  const queryClient = useQueryClient();
  const [appleAvailable, setAppleAvailable] = useState(false);
  const [email, setEmail] = useState('');
  const [code, setCode] = useState('');
  const [codeSentTo, setCodeSentTo] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    void AppleAuthentication.isAvailableAsync().then(setAppleAvailable, () => setAppleAvailable(false));
  }, []);

  const complete = async (pair: TokenPair) => {
    await signedIn(pair);
    await queryClient.invalidateQueries();
    // Recordings blocked by the guest limit can go now.
    void flush(true);
    goBack();
  };

  const run = async (work: () => Promise<void>) => {
    setBusy(true);
    setMessage(null);
    try {
      await work();
    } catch (e) {
      setMessage(errorText(e));
    } finally {
      setBusy(false);
    }
  };

  const apple = () =>
    run(async () => {
      let credential: AppleAuthentication.AppleAuthenticationCredential;
      try {
        credential = await AppleAuthentication.signInAsync({
          requestedScopes: [AppleAuthentication.AppleAuthenticationScope.EMAIL],
        });
      } catch (e) {
        // Closing the Apple sheet is not an error worth showing.
        if ((e as { code?: string }).code === 'ERR_REQUEST_CANCELED') return;
        throw e;
      }
      if (!credential.identityToken) throw new Error('no identity token');
      await complete(await signInWithApple(credential.identityToken));
    });

  const sendCode = () =>
    run(async () => {
      const address = email.trim();
      if (!EMAIL.test(address)) {
        setMessage(tr.signIn.invalidEmail);
        return;
      }
      await requestEmailCode(address);
      setCodeSentTo(address);
    });

  const verify = () =>
    run(async () => {
      if (!codeSentTo) return;
      await complete(await verifyEmailCode(codeSentTo, code.trim()));
    });

  return (
    <Screen>
      <Title>{tr.signIn.title}</Title>
      <Body muted>{signInIntroText}</Body>
      {appleAvailable ? (
        <AppleAuthentication.AppleAuthenticationButton
          buttonType={AppleAuthentication.AppleAuthenticationButtonType.SIGN_IN}
          buttonStyle={AppleAuthentication.AppleAuthenticationButtonStyle.BLACK}
          cornerRadius={26}
          style={styles.apple}
          onPress={() => void apple()}
        />
      ) : null}
      <Card>
        {codeSentTo === null ? (
          <>
            <Field
              label={tr.signIn.emailLabel}
              value={email}
              onChangeText={setEmail}
              autoCapitalize="none"
              autoComplete="email"
              keyboardType="email-address"
              textContentType="emailAddress"
            />
            <Button label={tr.signIn.sendCode} disabled={busy} onPress={() => void sendCode()} />
          </>
        ) : (
          <>
            <Body>{tr.signIn.codeSent(codeSentTo)}</Body>
            <Field
              label={tr.signIn.codeLabel}
              value={code}
              onChangeText={setCode}
              keyboardType="number-pad"
              textContentType="oneTimeCode"
              autoComplete="one-time-code"
              maxLength={6}
            />
            <Button label={tr.signIn.verify} disabled={busy || code.trim().length !== 6} onPress={() => void verify()} />
            <Button label={tr.signIn.sendCode} variant="secondary" disabled={busy} onPress={() => void sendCode()} />
          </>
        )}
      </Card>
      {busy ? <Loading /> : null}
      {message ? <Body>{message}</Body> : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  apple: { height: 52 },
});
