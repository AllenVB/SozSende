/** The browser downloads the export as a file. */
export async function saveExport(json: string, _title: string): Promise<void> {
  const url = URL.createObjectURL(new Blob([json], { type: 'application/json' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = 'prova-verilerim.json';
  link.click();
  URL.revokeObjectURL(url);
}
