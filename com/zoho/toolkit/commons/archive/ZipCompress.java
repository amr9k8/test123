package com.zoho.toolkit.commons.archive;

import com.google.auto.value.AutoValue;
import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import lombok.Generated;

@AutoValue
public abstract class ZipCompress implements CompressArchive<Zip>, Zip {
   static ZipCompress.Builder builder() {
      return new $AutoValue_ZipCompress.Builder()
         .baseDirInclusion(BaseDirInclusion.ENTIRE)
         .entriesToInclude(Collections.emptyList())
         .method(ZipCompress.Method.Deflate)
         .encryptionMethod(ZipCompress.EncryptionMethod.ZipCrypto)
         .noOfThreads(-1)
         .level(ZipCompress.Level.Normal)
         .entriesToExclude(Collections.emptyList())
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

   public abstract ZipCompress.Method method();

   public abstract ZipCompress.Level level();

   public abstract ZipCompress.EncryptionMethod encryptionMethod();

   public abstract int noOfThreads();

   public abstract ZipCompress.Builder toBuilder();

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder {
      private boolean validateExtension = true;

      public abstract ZipCompress.Builder archiveFile(Path var1);

      abstract Path archiveFile();

      public abstract ZipCompress.Builder baseDirectory(Path var1);

      abstract Path baseDirectory();

      public abstract ZipCompress.Builder baseDirInclusion(BaseDirInclusion var1);

      abstract BaseDirInclusion baseDirInclusion();

      public abstract ZipCompress.Builder entriesToInclude(List<String> var1);

      abstract List<String> entriesToInclude();

      public abstract ZipCompress.Builder entriesToExclude(List<String> var1);

      public abstract ZipCompress.Builder entriesToIncludeRecursively(List<String> var1);

      abstract List<String> entriesToIncludeRecursively();

      public abstract ZipCompress.Builder entriesToExcludeRecursively(List<String> var1);

      public abstract ZipCompress.Builder method(ZipCompress.Method var1);

      public abstract ZipCompress.Builder level(ZipCompress.Level var1);

      public abstract ZipCompress.Builder encryptionMethod(ZipCompress.EncryptionMethod var1);

      public ZipCompress.Builder useHalfOfAvailableThreads() {
         return this.noOfThreads(Runtime.getRuntime().availableProcessors() / 2);
      }

      public abstract ZipCompress.Builder noOfThreads(int var1);

      public ZipCompress.Builder validateExtension(boolean validate) {
         this.validateExtension = validate;
         return this;
      }

      @Nullable
      public abstract ZipCompress.Builder password(@Nullable char[] var1);

      public ZipCompress.Builder password(@Nullable String password) {
         return this.password(password.toCharArray());
      }

      abstract ZipCompress autoBuild();

      public ZipCompress build() {
         if (this.validateExtension && !String.valueOf(this.archiveFile()).endsWith(".zip")) {
            throw new IllegalArgumentException("Unsupported format. use zip extension or don't validate extension using validateExtension(false)");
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

            this.archiveFile(this.archiveFile().toAbsolutePath());
            this.baseDirectory(this.baseDirectory().toAbsolutePath());
            return this.autoBuild();
         }
      }
   }

   public static enum EncryptionMethod {
      ZipCrypto,
      AES256;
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
      Deflate,
      Deflate64,
      BZip2,
      LZMA,
      PPMd,
      Copy;
   }
}
