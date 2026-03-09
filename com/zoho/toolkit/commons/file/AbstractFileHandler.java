package com.zoho.toolkit.commons.file;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import lombok.NonNull;

abstract class AbstractFileHandler implements FileHandler {
   @Override
   public final void createFileWithDirectories(@NonNull Path path) {
      Objects.requireNonNull(path, "path is marked non-null but is null");
      if (Files.exists(path)) {
         if (!Files.isRegularFile(path)) {
            throw new UnsupportedOperationException("Provide path [" + path + "] already exists and is not a file");
         }
      } else {
         this.internalCreateFileWithDirectories(path);
      }
   }

   protected abstract void internalCreateFileWithDirectories(Path var1);

   @Override
   public final void delete(@NonNull Path path) {
      Objects.requireNonNull(path, "path is marked non-null but is null");
      if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
         this.internalDelete(path);
      }
   }

   protected abstract void internalDelete(Path var1);

   @Override
   public final void cleanDirectory(@NonNull Path directory) {
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      validateIsDirectory(directory);
      this.internalCleanDirectory(directory);
   }

   protected abstract void internalCleanDirectory(Path var1);

   @Override
   public final void copyIntoDirectory(@NonNull Path source, @NonNull Path directory) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      checkExists(source);
      this.internalCopy(source, directory.resolve(source.getFileName()));
   }

   @Override
   public final void copy(@NonNull Path source, @NonNull Path destination) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(destination, "destination is marked non-null but is null");
      checkExists(source);
      if (isFile(source) && Files.isDirectory(destination)) {
         throw new IllegalArgumentException(
            "Given file ["
               + source
               + "] cannot be moved because directory ["
               + destination
               + "] already exists. Check moveIntoDirectory if the file needs to be moved into the directory."
         );
      } else {
         this.internalCopy(source, destination);
      }
   }

   protected abstract void internalCopy(Path var1, Path var2);

   @Override
   public final void moveIntoDirectory(@NonNull Path source, @NonNull Path directory) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      checkExists(source);
      this.internalMove(source, directory.resolve(source.getFileName()));
   }

   @Override
   public final void move(@NonNull Path source, @NonNull Path destination) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(destination, "destination is marked non-null but is null");
      checkExists(source);
      this.internalMove(source, destination);
   }

   protected abstract void internalMove(Path var1, Path var2);

   protected static UnsupportedOperationException unknownFileType(Path source) {
      return new UnsupportedOperationException("Unknown File type for [" + name(source) + "]");
   }

   protected static String name(Path source) {
      return source.normalize().toAbsolutePath().toString();
   }

   protected static boolean isFile(Path source) {
      return Files.isRegularFile(source) || Files.isSymbolicLink(source);
   }

   protected static void validateIsDirectory(Path directory) {
      if (!Files.isDirectory(directory)) {
         throw new IllegalArgumentException("Provided path [" + name(directory) + "] should be directory");
      }
   }

   protected static void checkExists(Path source) {
      if (!Files.exists(source)) {
         throw new IllegalArgumentException("Provided path [" + name(source) + "] should be present");
      }
   }
}
