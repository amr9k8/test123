package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;

final class AutoValue_SevenZipExtract extends $AutoValue_SevenZipExtract {
   AutoValue_SevenZipExtract(
      Path archiveFile,
      Path destination,
      List<String> entriesToInclude,
      char[] password,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      int noOfThreads
   ) {
      super(archiveFile, destination, entriesToInclude, password, entriesToExclude, entriesToIncludeRecursively, entriesToExcludeRecursively, noOfThreads);
   }

   @Override
   public final String toString() {
      return "SevenZipExtract{archiveFile="
         + this.archiveFile()
         + ", destination="
         + this.destination()
         + ", entriesToInclude="
         + this.entriesToInclude()
         + ", password="
         + (this.password() != null ? "██" : null)
         + ", entriesToExclude="
         + this.entriesToExclude()
         + ", entriesToIncludeRecursively="
         + this.entriesToIncludeRecursively()
         + ", entriesToExcludeRecursively="
         + this.entriesToExcludeRecursively()
         + ", noOfThreads="
         + this.noOfThreads()
         + '}';
   }
}
