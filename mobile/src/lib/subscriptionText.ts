/** "P1M" → "aylık"; the store's ISO 8601 period in words for the paywall (App Review 3.1.2). */
export function periodLabel(iso: string | null | undefined): string | null {
  switch (iso) {
    case 'P1W':
    case 'P7D':
      return 'haftalık';
    case 'P1M':
      return 'aylık';
    case 'P3M':
      return '3 aylık';
    case 'P6M':
      return '6 aylık';
    case 'P1Y':
    case 'P12M':
      return 'yıllık';
    default:
      return null;
  }
}
