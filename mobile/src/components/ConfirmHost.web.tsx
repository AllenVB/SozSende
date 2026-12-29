import { Modal, StyleSheet, View } from 'react-native';
import { tr } from '../i18n/tr';
import { useDialog } from '../lib/confirm.web';
import { spacing } from '../theme/theme';
import { Body, Button, Card, Heading } from './ui';

export function ConfirmHost() {
  const open = useDialog((s) => s.open);
  const close = () => useDialog.setState({ open: null });
  if (!open) return null;
  const question = 'onConfirm' in open ? open : null;
  return (
    <Modal transparent visible animationType="fade" onRequestClose={close}>
      <View style={styles.backdrop}>
        <Card style={styles.dialog}>
          <Heading>{open.title}</Heading>
          {question?.body ? <Body>{question.body}</Body> : null}
          {question ? (
            <>
              <Button label={tr.common.cancel} onPress={close} />
              <Button
                label={question.action}
                variant="secondary"
                onPress={() => {
                  close();
                  question.onConfirm();
                }}
              />
            </>
          ) : (
            <Button label={tr.common.close} onPress={close} />
          )}
        </Card>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: spacing.lg,
    backgroundColor: 'rgba(16, 22, 13, 0.55)',
  },
  dialog: { width: '100%', maxWidth: 440 },
});
