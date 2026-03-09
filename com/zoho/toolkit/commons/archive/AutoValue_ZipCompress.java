package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;

final class AutoValue_ZipCompress extends $AutoValue_ZipCompress {
   AutoValue_ZipCompress(
      Path archiveFile,
      Path baseDirectory,
      BaseDirInclusion baseDirInclusion,
      List<String> entriesToInclude,
      char[] password,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      ZipCompress.Method method,
      ZipCompress.Level level,
      ZipCompress.EncryptionMethod encryptionMethod,
      int noOfThreads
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
         encryptionMethod,
         noOfThreads
      );
   }

   @Override
   public final String toString() {
      return "ZipCompress{archiveFile="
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
         + ", encryptionMethod="
         + this.encryptionMethod()
         + ", noOfThreads="
         + this.noOfThreads()
         + '}';
   }
}
