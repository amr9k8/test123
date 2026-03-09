package com.zoho.toolkit.commons.archive;

import com.google.auto.value.AutoValue;
import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

@AutoValue
public abstract class SevenZipExtract implements ExtractArchive<SevenZip>, SevenZip {
   static SevenZipExtract.Builder builder() {
      return new $AutoValue_SevenZipExtract.Builder()
         .entriesToInclude(Collections.emptyList())
         .entriesToExclude(Collections.emptyList())
         .noOfThreads(-1)
         .entriesToIncludeRecursively(Collections.emptyList())
         .entriesToExcludeRecursively(Collections.emptyList());
   }

   @Override
   public abstract Path archiveFile();

   @Override
   public abstract Path destination();

   @Override
   public abstract List<String> entriesToInclude();

   @Nullable
   @Override
   public abstract char[] password();

   public abstract List<String> entriesToExclude();

   public abstract List<String> entriesToIncludeRecursively();

   public abstract List<String> entriesToExcludeRecursively();

   public abstract int noOfThreads();

   public abstract SevenZipExtract.Builder toBuilder();

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder {
      public abstract SevenZipExtract.Builder archiveFile(Path var1);

      abstract Path archiveFile();

      public abstract SevenZipExtract.Builder entriesToInclude(List<String> var1);

      public abstract SevenZipExtract.Builder entriesToExclude(List<String> var1);

      public abstract SevenZipExtract.Builder entriesToIncludeRecursively(List<String> var1);

      public abstract SevenZipExtract.Builder entriesToExcludeRecursively(List<String> var1);

      @Nullable
      public abstract SevenZipExtract.Builder password(char[] var1);

      public SevenZipExtract.Builder password(@Nullable String password) {
         return this.password(password.toCharArray());
      }

      public abstract SevenZipExtract.Builder destination(Path var1);

      abstract Path destination();

      public SevenZipExtract.Builder useHalfOfAvailableThreads() {
         return this.noOfThreads(Runtime.getRuntime().availableProcessors() / 2);
      }

      public abstract SevenZipExtract.Builder noOfThreads(int var1);

      abstract SevenZipExtract autoBuild();

      public SevenZipExtract build() {
         this.archiveFile(this.archiveFile().toAbsolutePath());
         this.destination(this.destination().toAbsolutePath());
         return this.autoBuild();
      }
   }
}
