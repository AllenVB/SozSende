import { File, Paths } from 'expo-file-system';
import { Share } from 'react-native';

/** Hands the export to the share sheet; the copy in the cache is removed right after. */
export async function saveExport(json: string, title: string): Promise<void> {
  const file = new File(Paths.cache, 'prova-verilerim.json');
  try {
    if (file.exists) file.delete();
    file.create();
    file.write(json);
    await Share.share({ url: file.uri, title });
  } finally {
    if (file.exists) file.delete();
  }
}
