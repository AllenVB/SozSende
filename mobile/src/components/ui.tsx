import type { ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
  type StyleProp,
  type TextInputProps,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { tr } from '../i18n/tr';
import { bubble, fonts, MIN_TOUCH, spacing, useTheme, useWide, type Palette } from '../theme/theme';
import { Icon, type IconName } from './Icon';

type ScreenProps = {
  children: ReactNode;
  scroll?: boolean;
  /** Lets the content use a second column on wide screens; reading text stays narrow otherwise. */
  wide?: boolean;
};

export function Screen({ children, scroll = true, wide = false }: ScreenProps) {
  const theme = useTheme();
  const roomy = useWide();
  const content = [styles.content, roomy && styles.contentRoomy, { maxWidth: wide ? 1080 : 720 }];
  const body = scroll ? (
    <ScrollView contentContainerStyle={content} keyboardShouldPersistTaps="handled">
      {children}
    </ScrollView>
  ) : (
    <View style={[content, styles.flex]}>{children}</View>
  );
  return <SafeAreaView style={[styles.flex, { backgroundColor: theme.background }]}>{body}</SafeAreaView>;
}

/** Two columns side by side on wide screens, one below the other on phones. */
export function Columns({ left, right, center = false }: { left: ReactNode; right: ReactNode; center?: boolean }) {
  const wide = useWide();
  if (!wide || !left || !right) {
    return (
      <>
        {left}
        {right}
      </>
    );
  }
  return (
    <View style={[styles.columns, center && styles.columnsCenter]}>
      <View style={styles.column}>{left}</View>
      <View style={styles.column}>{right}</View>
    </View>
  );
}

export function Title({ children }: { children: ReactNode }) {
  const theme = useTheme();
  const wide = useWide();
  return (
    <Text accessibilityRole="header" style={[styles.title, wide && styles.titleWide, { color: theme.text }]}>
      {children}
    </Text>
  );
}

/** Section title inside a card. */
export function Heading({ children, color }: { children: ReactNode; color?: string }) {
  const theme = useTheme();
  return (
    <Text accessibilityRole="header" style={[styles.heading, { color: color ?? theme.text }]}>
      {children}
    </Text>
  );
}

type BodyProps = { children: ReactNode; muted?: boolean; strong?: boolean; color?: string; style?: StyleProp<TextStyle> };

export function Body({ children, muted = false, strong = false, color, style }: BodyProps) {
  const theme = useTheme();
  return (
    <Text
      style={[
        styles.body,
        muted && styles.bodyMuted,
        strong && styles.strong,
        { color: color ?? (muted ? theme.textMuted : theme.text) },
        style,
      ]}
    >
      {children}
    </Text>
  );
}

export type Tone = 'surface' | 'soft' | 'voice';

export function toneColor(theme: Palette, tone: Tone): string {
  return tone === 'voice' ? theme.voiceSoft : tone === 'soft' ? theme.soft : theme.surface;
}

type CardProps = { children: ReactNode; style?: StyleProp<ViewStyle>; tone?: Tone; from?: keyof typeof bubble };

/** A speech bubble; {@code from="me"} for the user's own results. */
export function Card({ children, style, tone = 'surface', from = 'app' }: CardProps) {
  const theme = useTheme();
  return (
    <View style={[styles.card, bubble[from], { backgroundColor: toneColor(theme, tone) }, style]}>{children}</View>
  );
}

type ButtonProps = {
  label: string;
  onPress: () => void;
  variant?: 'primary' | 'secondary';
  disabled?: boolean;
  icon?: IconName;
  accessibilityHint?: string;
};

export function Button({ label, onPress, variant = 'primary', disabled = false, icon, accessibilityHint }: ButtonProps) {
  const theme = useTheme();
  const wide = useWide();
  const primary = variant === 'primary';
  const color = primary ? theme.onPrimary : theme.text;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityHint={accessibilityHint}
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        primary ? styles.buttonPrimary : styles.buttonSecondary,
        wide && styles.buttonWide,
        { backgroundColor: primary ? theme.primary : theme.soft, opacity: disabled ? 0.5 : pressed ? 0.8 : 1 },
      ]}
    >
      {icon ? <Icon name={icon} color={color} size={20} /> : null}
      <Text style={[primary ? styles.buttonLabel : styles.buttonLabelSecondary, { color }]}>{label}</Text>
    </Pressable>
  );
}

type RowProps = {
  icon?: IconName;
  title: string;
  subtitle?: string;
  /** Short value on the right, e.g. a score. */
  value?: string;
  tone?: Tone;
  from?: keyof typeof bubble;
  onPress: () => void;
  disabled?: boolean;
  accessibilityLabel?: string;
  accessibilityHint?: string;
};

/** A whole bubble that opens something. */
export function LinkRow({
  icon, title, subtitle, value, tone = 'surface', from = 'app', onPress, disabled = false, accessibilityLabel, accessibilityHint,
}: RowProps) {
  const theme = useTheme();
  const onTone = tone === 'voice' ? theme.onVoiceSoft : theme.text;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel ?? title}
      accessibilityHint={accessibilityHint ?? (accessibilityLabel ? undefined : subtitle)}
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        styles.row,
        bubble[from],
        { backgroundColor: toneColor(theme, tone), opacity: disabled ? 0.55 : pressed ? 0.8 : 1 },
      ]}
    >
      {icon ? (
        <View style={[styles.rowIcon, { backgroundColor: tone === 'voice' ? theme.voice : theme.soft }]}>
          <Icon name={icon} color={tone === 'voice' ? theme.onVoice : theme.text} />
        </View>
      ) : null}
      <View style={styles.flex}>
        <Text style={[styles.rowTitle, { color: onTone }]}>{title}</Text>
        {subtitle ? (
          <Text style={[styles.rowSubtitle, { color: tone === 'voice' ? onTone : theme.textMuted }]}>{subtitle}</Text>
        ) : null}
      </View>
      {value ? <Text style={[styles.rowValue, { color: onTone }]}>{value}</Text> : null}
    </Pressable>
  );
}

/** One choice of a single-select group (rendered as a radio for VoiceOver). */
export function Choice({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  const theme = useTheme();
  return (
    <Pressable
      accessibilityRole="radio"
      accessibilityLabel={label}
      accessibilityState={{ checked: selected }}
      onPress={onPress}
      style={[styles.choice, { backgroundColor: selected ? theme.primary : theme.track }]}
    >
      <Text style={[styles.choiceLabel, { color: selected ? theme.onPrimary : theme.text }]}>{label}</Text>
    </Pressable>
  );
}

export function ChoiceRow({ children }: { children: ReactNode }) {
  return (
    <View accessibilityRole="radiogroup" style={styles.choiceRow}>
      {children}
    </View>
  );
}

type FieldProps = Omit<TextInputProps, 'accessibilityLabel' | 'placeholderTextColor'> & {
  label: string;
  invalid?: boolean;
};

/** Text input; the label is read by VoiceOver and shown as the placeholder unless one is given. */
export function Field({ label, invalid = false, placeholder = label, style, ...input }: FieldProps) {
  const theme = useTheme();
  return (
    <TextInput
      {...input}
      accessibilityLabel={label}
      placeholder={placeholder}
      placeholderTextColor={theme.textMuted}
      style={[
        styles.field,
        { color: theme.text, backgroundColor: theme.background, borderColor: invalid ? theme.warning : theme.background },
        style,
      ]}
    />
  );
}

export function Loading({ label = tr.common.loading }: { label?: string }) {
  const theme = useTheme();
  return (
    <View style={styles.center} accessibilityLabel={label} accessible>
      <ActivityIndicator color={theme.primary} />
      <Body muted>{label}</Body>
    </View>
  );
}

export function ErrorState({ message = tr.common.error, onRetry }: { message?: string; onRetry?: () => void }) {
  return (
    <View style={styles.center}>
      <Body style={styles.centerText}>{message}</Body>
      {onRetry ? <Button label={tr.common.retry} onPress={onRetry} variant="secondary" /> : null}
    </View>
  );
}

export function EmptyState({ message = tr.common.empty }: { message?: string }) {
  return (
    <View style={styles.center}>
      <Body muted style={styles.centerText}>
        {message}
      </Body>
    </View>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  content: { width: '100%', alignSelf: 'center', padding: 18, paddingBottom: spacing.xl, gap: 14 },
  contentRoomy: { padding: spacing.xl, gap: 20 },
  columns: { flexDirection: 'row', gap: 20, alignItems: 'flex-start' },
  columnsCenter: { alignItems: 'center', gap: 48 },
  column: { flex: 1, minWidth: 0, gap: 14 },
  title: { fontFamily: fonts.medium, fontSize: 30, lineHeight: 35 },
  titleWide: { fontSize: 38, lineHeight: 44 },
  heading: { fontFamily: fonts.medium, fontSize: 19, lineHeight: 25 },
  body: { fontFamily: fonts.regular, fontSize: 16, lineHeight: 23 },
  bodyMuted: { fontSize: 15, lineHeight: 21 },
  strong: { fontFamily: fonts.medium },
  card: { padding: 22, gap: 12 },
  button: {
    flexDirection: 'row',
    gap: spacing.sm,
    borderRadius: 26,
    alignItems: 'center',
    justifyContent: 'center',
  },
  buttonPrimary: { minHeight: 52, paddingHorizontal: spacing.lg, paddingVertical: 12 },
  buttonSecondary: { minHeight: 46, paddingHorizontal: 20, paddingVertical: 10 },
  buttonWide: { maxWidth: 480 },
  buttonLabel: { fontFamily: fonts.medium, fontSize: 17, textAlign: 'center', flexShrink: 1 },
  buttonLabelSecondary: { fontFamily: fonts.medium, fontSize: 16, textAlign: 'center', flexShrink: 1 },
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: 72, paddingHorizontal: 18, paddingVertical: 14 },
  rowIcon: { width: 44, height: 44, borderRadius: 22, alignItems: 'center', justifyContent: 'center' },
  rowTitle: { fontFamily: fonts.medium, fontSize: 17, lineHeight: 23 },
  rowSubtitle: { fontFamily: fonts.regular, fontSize: 14, lineHeight: 20 },
  rowValue: { fontFamily: fonts.medium, fontSize: 24 },
  choiceRow: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  choice: { minHeight: MIN_TOUCH, borderRadius: 22, paddingHorizontal: 18, justifyContent: 'center' },
  choiceLabel: { fontFamily: fonts.medium, fontSize: 15 },
  field: {
    minHeight: 52,
    borderRadius: 20,
    borderWidth: 2,
    paddingHorizontal: 18,
    paddingVertical: 12,
    fontFamily: fonts.regular,
    fontSize: 17,
  },
  center: { alignItems: 'center', justifyContent: 'center', gap: spacing.md, paddingVertical: spacing.lg },
  centerText: { textAlign: 'center' },
});
