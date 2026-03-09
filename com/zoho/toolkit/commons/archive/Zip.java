package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.Objects;
import lombok.NonNull;

public interface Zip extends Algorithm<Zip> {
   static ZipCompress.Builder compressBuilder() {
      return ZipCompress.builder();
   }

   static ZipExtract.Builder extractBuilder() {
      return ZipExtract.builder();
   }

   static ZipArchiver archiverBinary(@NonNull Path sevenZBinary) {
      Objects.requireNonNull(sevenZBinary, "sevenZBinary is marked non-null but is null");
      return new ZipArchiver(sevenZBinary, false);
   }

   static ZipArchiver archiverBaseDir(@NonNull Path sevenZBinaryPath) {
      Objects.requireNonNull(sevenZBinaryPath, "sevenZBinaryPath is marked non-null but is null");
      return new ZipArchiver(sevenZBinaryPath, true);
   }

   static Path sevenZBinaryLocation(@NonNull Path sevenZBaseDir) {
      Objects.requireNonNull(sevenZBaseDir, "sevenZBaseDir is marked non-null but is null");
      return AbstractArchiver.sevenZBinaryLocation(sevenZBaseDir);
   }

   @Override
   default String algorithm() {
      return "zip";
   }
}
