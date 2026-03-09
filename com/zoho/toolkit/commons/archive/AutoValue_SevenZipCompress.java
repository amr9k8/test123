package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;

final class AutoValue_SevenZipCompress extends $AutoValue_SevenZipCompress {
   AutoValue_SevenZipCompress(
      Path archiveFile,
      Path baseDirectory,
      BaseDirInclusion baseDirInclusion,
      List<String> entriesToInclude,
      char[] password,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      SevenZipCompress.Method method,
      SevenZipCompress.Level level,
      int noOfThreads,
      int memoryPercentage,
      boolean encryptHeader
   ) {
      super(
         archiveFile,
         baseDirectory,
         baseDirInclusion,
         entriesToInclude,
         password,
         entriesToExclude,
         entriesToIncludeRecursively,
         entriesToExcludeRecursively,
         method,
         level,
         noOfThreads,
         memoryPercentage,
         encryptHeader
      );
   }

   @Override
   public final String toString() {
      return "SevenZipCompress{archiveFile="
         + this.archiveFile()
         + ", baseDirectory="
         + this.baseDirectory()
         + ", baseDirInclusion="
         + this.baseDirInclusion()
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
         + ", method="
         + this.method()
         + ", level="
         + this.level()
         + ", noOfThreads="
         + this.noOfThreads()
         + ", memoryPercentage="
         + this.memoryPercentage()
         + ", encryptHeader="
         + this.encryptHeader()
         + '}';
   }
}
