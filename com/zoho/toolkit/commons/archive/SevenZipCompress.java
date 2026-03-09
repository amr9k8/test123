package com.zoho.toolkit.commons.archive;

import com.google.auto.value.AutoValue;
import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import lombok.Generated;

@AutoValue
public abstract class SevenZipCompress implements CompressArchive<SevenZip>, SevenZip {
   static SevenZipCompress.Builder builder() {
      return new $AutoValue_SevenZipCompress.Builder()
         .noOfThreads(-1)
         .memoryPercentage(-1)
         .baseDirInclusion(BaseDirInclusion.ENTIRE)
         .entriesToInclude(Collections.emptyList())
         .method(SevenZipCompress.Method.LZMA2)
         .level(SevenZipCompress.Level.Normal)
         .entriesToExclude(Collections.emptyList())
         .encryptHeader(true)
         .entriesToIncludeRecursively(Collections.emptyList())
         .entriesToExcludeRecursively(Collections.emptyList());
   }

   @Override
   public abstract Path archiveFile();

   @Override
   public abstract Path baseDirectory();

   @Override
   public abstract BaseDirInclusion baseDirInclusion();

   @Override
   public abstract List<String> entriesToInclude();

   @Nullable
   @Override
   public abstract char[] password();

   public abstract List<String> entriesToExclude();

   public abstract List<String> entriesToIncludeRecursively();

   public abstract List<String> entriesToExcludeRecursively();

   public abstract SevenZipCompress.Method method();

   public abstract SevenZipCompress.Level level();

   public abstract int noOfThreads();

   public abstract int memoryPercentage();

   public abstract boolean encryptHeader();

   public abstract SevenZipCompress.Builder toBuilder();

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder {
      private boolean validateExtension = true;

      public abstract SevenZipCompress.Builder archiveFile(Path var1);

      abstract Path archiveFile();

      public abstract SevenZipCompress.Builder baseDirectory(Path var1);

      abstract Path baseDirectory();

      public abstract SevenZipCompress.Builder baseDirInclusion(BaseDirInclusion var1);

      abstract BaseDirInclusion baseDirInclusion();

      public abstract SevenZipCompress.Builder encryptHeader(Boolean var1);

      public abstract SevenZipCompress.Builder entriesToInclude(List<String> var1);

      abstract List<String> entriesToInclude();

      public abstract SevenZipCompress.Builder entriesToExclude(List<String> var1);

      public abstract SevenZipCompress.Builder entriesToIncludeRecursively(List<String> var1);

      abstract List<String> entriesToIncludeRecursively();

      public abstract SevenZipCompress.Builder entriesToExcludeRecursively(List<String> var1);

      public abstract SevenZipCompress.Builder method(SevenZipCompress.Method var1);

      public abstract SevenZipCompress.Builder level(SevenZipCompress.Level var1);

      public SevenZipCompress.Builder useHalfOfAvailableThreads() {
         return this.noOfThreads(Runtime.getRuntime().availableProcessors() / 2);
      }

      public abstract SevenZipCompress.Builder noOfThreads(int var1);

      public SevenZipCompress.Builder validateExtension(boolean validate) {
         this.validateExtension = validate;
         return this;
      }

      public SevenZipCompress.Builder useHalfOfAvailableMemory() {
         return this.memoryPercentage(50);
      }

      public abstract SevenZipCompress.Builder memoryPercentage(int var1);

      @Nullable
      public abstract SevenZipCompress.Builder password(@Nullable char[] var1);

      public SevenZipCompress.Builder password(@Nullable String password) {
         return this.password(password.toCharArray());
      }

      abstract SevenZipCompress autoBuild();

      public SevenZipCompress build() {
         if (this.validateExtension && !String.valueOf(this.archiveFile()).endsWith(".7z")) {
            throw new IllegalArgumentException("Unsupported format. use 7z extension or don't validate extension using validateExtension(false)");
         } else {
            if (this.entriesToInclude().size() == 0 && this.entriesToIncludeRecursively().size() == 0) {
               if (this.baseDirInclusion().equals(BaseDirInclusion.SELECTIVE)
                  && this.entriesToInclude().isEmpty()
                  && this.entriesToIncludeRecursively().isEmpty()) {
                  throw new IllegalArgumentException("Entries needed for Base directory inclusion SELECTIVE");
               }
            } else {
               this.baseDirInclusion(BaseDirInclusion.SELECTIVE);
            }

            if (Files.exists(this.archiveFile())) {
               this.encryptHeader(false);
            }

            this.archiveFile(this.archiveFile().toAbsolutePath());
            this.baseDirectory(this.baseDirectory().toAbsolutePath());
            return this.autoBuild();
         }
      }
   }

   public static enum Level {
      Store(0),
      Fastest(1),
      Fast(3),
      Normal(5),
      Maximum(7),
      Ultra(9);

      private final int level;

      @Generated
      private Level(int level) {
         this.level = level;
      }

      @Generated
      public int level() {
         return this.level;
      }
   }

   public static enum Method {
      LZMA2,
      LZMA,
      PPMd,
      BZip2,
      Copy;
   }
}
