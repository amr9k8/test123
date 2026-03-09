package com.zoho.toolkit.commons.archive;

import com.google.auto.value.AutoValue;
import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

@AutoValue
public abstract class ZipExtract implements ExtractArchive<Zip>, Zip {
   static ZipExtract.Builder builder() {
      return new $AutoValue_ZipExtract.Builder()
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

   public abstract ZipExtract.Builder toBuilder();

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder {
      public abstract ZipExtract.Builder archiveFile(Path var1);

      abstract Path archiveFile();

      public abstract ZipExtract.Builder entriesToInclude(List<String> var1);

      public abstract ZipExtract.Builder entriesToExclude(List<String> var1);

      public abstract ZipExtract.Builder entriesToIncludeRecursively(List<String> var1);

      public abstract ZipExtract.Builder entriesToExcludeRecursively(List<String> var1);

      @Nullable
      public abstract ZipExtract.Builder password(char[] var1);

      public ZipExtract.Builder password(@Nullable String password) {
         return this.password(password.toCharArray());
      }

      public abstract ZipExtract.Builder destination(Path var1);

      abstract Path destination();

      public ZipExtract.Builder useHalfOfAvailableThreads() {
         return this.noOfThreads(Runtime.getRuntime().availableProcessors() / 2);
      }

      public abstract ZipExtract.Builder noOfThreads(int var1);

      abstract ZipExtract autoBuild();

      public ZipExtract build() {
         this.archiveFile(this.archiveFile().toAbsolutePath());
         this.destination(this.destination().toAbsolutePath());
         return this.autoBuild();
      }
   }
}
