package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.Objects;
import lombok.NonNull;

public interface SevenZip extends Algorithm<SevenZip> {
   static SevenZipCompress.Builder compressBuilder() {
      return SevenZipCompress.builder();
   }

   static SevenZipExtract.Builder extractBuilder() {
      return SevenZipExtract.builder();
   }

   static SevenZipArchiver archiverBinary(@NonNull Path sevenZBinary) {
      Objects.requireNonNull(sevenZBinary, "sevenZBinary is marked non-null but is null");
      return new SevenZipArchiver(sevenZBinary, false);
   }

   static SevenZipArchiver archiverBaseDir(@NonNull Path sevenZBaseDir) {
      Objects.requireNonNull(sevenZBaseDir, "sevenZBaseDir is marked non-null but is null");
      return new SevenZipArchiver(sevenZBaseDir, true);
   }

   static Path sevenZBinaryLocation(@NonNull Path sevenZBaseDir) {
      Objects.requireNonNull(sevenZBaseDir, "sevenZBaseDir is marked non-null but is null");
      return AbstractArchiver.sevenZBinaryLocation(sevenZBaseDir);
   }

   @Override
   default String algorithm() {
      return "7z";
   }
}
