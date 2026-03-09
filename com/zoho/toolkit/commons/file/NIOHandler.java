package com.zoho.toolkit.commons.file;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.Consumer;
import lombok.Generated;

public class NIOHandler extends AbstractFileHandler {
   @Override
   protected void internalCreateFileWithDirectories(Path path) {
      this.checkAndCreateDir(path.getParent());

      try {
         Files.createFile(path);
      } catch (IOException var3) {
         throw new UncheckedIOException(var3);
      }
   }

   @Override
   protected void internalDelete(Path path) {
      if (isFile(path)) {
         this.deleteRegularFile(path);
      } else {
         if (!Files.isDirectory(path)) {
            throw unknownFileType(path);
         }

         this.cleanExistingDirectory(path, true);
      }
   }

   private void walkFileTree(Path source, Consumer<Path> preVisitDirectory, Consumer<Path> visitFile, Consumer<Path> postVisitDirectory) {
      try {
         Files.walkFileTree(source, new NIOHandler.OperationFileVisitor(preVisitDirectory, visitFile, postVisitDirectory));
      } catch (IOException var6) {
         throw new UncheckedIOException(var6);
      }
   }

   private void cleanExistingDirectory(Path path, boolean deletedRootDir) {
      Consumer<Path> dirCleaner = deletedRootDir ? this::deleteRegularFile : dir -> {
         if (!dir.equals(path)) {
            this.deleteRegularFile(dir);
         }
      };
      this.walkFileTree(path, dir -> {
      }, this::deleteRegularFile, dirCleaner);
   }

   private void deleteRegularFile(Path path) {
      try {
         Files.deleteIfExists(path);
      } catch (IOException var3) {
         throw new UncheckedIOException(var3);
      }
   }

   @Override
   protected void internalCleanDirectory(Path directory) {
      this.cleanExistingDirectory(directory, false);
   }

   @Override
   protected void internalCopy(Path source, Path destination) {
      if (isFile(source)) {
         this.checkAndCreateDir(destination.getParent());
         this.copyFile(source, destination);
      } else {
         if (!Files.isDirectory(source)) {
            throw unknownFileType(source);
         }

         this.checkAndCreateDir(destination);
         this.copyDirectory(source, destination);
      }
   }

   private void copyDirectory(Path source, Path destination) {
      this.walkFileTree(source, dir -> {
         this.checkAndCreateDir(destination.resolve(source.relativize(dir)));
      }, file -> {
         this.copyFile(file, destination.resolve(source.relativize(file)));
      }, dir -> {
      });
   }

   private void copyFile(Path source, Path destination) {
      try {
         Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }
   }

   private void checkAndCreateDir(Path directory) {
      if (Files.exists(directory) && !Files.isDirectory(directory)) {
         throw new IllegalStateException("[" + name(directory) + "] is already present and its not a directory");
      } else {
         try {
            Files.createDirectories(directory);
         } catch (IOException var3) {
            throw new UncheckedIOException(var3);
         }
      }
   }

   @Override
   protected void internalMove(Path source, Path destination) {
      checkExists(source);
      if (isFile(source)) {
         this.checkAndCreateDir(destination.getParent());
         this.moveFile(source, destination);
      } else {
         if (!Files.isDirectory(source)) {
            throw unknownFileType(source);
         }

         this.checkAndCreateDir(destination);
         this.moveDirectory(source, destination);
      }
   }

   private void moveDirectory(Path source, Path destination) {
      this.walkFileTree(source, dir -> {
         this.checkAndCreateDir(destination.resolve(source.relativize(dir)));
      }, file -> {
         this.moveFile(file, destination.resolve(source.relativize(file)));
      }, this::deleteRegularFile);
   }

   private void moveFile(Path source, Path destination) {
      try {
         Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }
   }

   private static class OperationFileVisitor extends SimpleFileVisitor<Path> {
      private final Consumer<Path> preVisitDirectory;
      private final Consumer<Path> visitFile;
      private final Consumer<Path> postVisitDirectory;

      public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
         this.preVisitDirectory.accept(dir);
         return FileVisitResult.CONTINUE;
      }

      public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
         this.visitFile.accept(file);
         return FileVisitResult.CONTINUE;
      }

      public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
         if (exc != null) {
            throw exc;
         } else {
            this.postVisitDirectory.accept(dir);
            return FileVisitResult.CONTINUE;
         }
      }

      @Generated
      public OperationFileVisitor(Consumer<Path> preVisitDirectory, Consumer<Path> visitFile, Consumer<Path> postVisitDirectory) {
         this.preVisitDirectory = preVisitDirectory;
         this.visitFile = visitFile;
         this.postVisitDirectory = postVisitDirectory;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public FileVisitResult postVisitDirectory(Object var1, IOException var2) throws IOException {
         return this.postVisitDirectory((Path)var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public FileVisitResult visitFile(Object var1, BasicFileAttributes var2) throws IOException {
         return this.visitFile((Path)var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public FileVisitResult preVisitDirectory(Object var1, BasicFileAttributes var2) throws IOException {
         return this.preVisitDirectory((Path)var1, var2);
      }
   }
}
