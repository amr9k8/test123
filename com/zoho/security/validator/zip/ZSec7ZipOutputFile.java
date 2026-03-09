package com.zoho.security.validator.zip;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile;

class ZSec7ZipOutputFile {
   static void putEntryTo7ZIP(SevenZOutputFile sevenZipOutputFile, String entryName, boolean isDirectory, InputStream entryStream) throws IOException {
      SevenZArchiveEntry sevenZEntry = sevenZipOutputFile.createArchiveEntry(new File(entryName), entryName);
      sevenZipOutputFile.putArchiveEntry(sevenZEntry);
      sevenZEntry.setDirectory(isDirectory);

      try {
         if (entryStream != null) {
            byte[] buffer = new byte[8192];

            int bytesRead;
            while ((bytesRead = entryStream.read(buffer)) > 0) {
               sevenZipOutputFile.write(buffer, 0, bytesRead);
            }
         }
      } finally {
         sevenZipOutputFile.closeArchiveEntry();
      }
   }
}
