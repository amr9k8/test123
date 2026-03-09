package com.zoho.toolkit.commons.file;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Generated;
import lombok.NonNull;

class OperationFileHandler implements FileHandler {
   private final OperationFileHandler.Operation operation;

   @Override
   public void createFileWithDirectories(@NonNull Path path) {
      Objects.requireNonNull(path, "path is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.createFileWithDirectories(path);
      }, () -> {
         return Collections.singletonList(path);
      }, "createFileWithDirectories");
   }

   @Override
   public void delete(@NonNull Path path) {
      Objects.requireNonNull(path, "path is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.delete(path);
      }, () -> {
         return Collections.singletonList(path);
      }, "delete");
   }

   @Override
   public void cleanDirectory(@NonNull Path directory) {
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.cleanDirectory(directory);
      }, () -> {
         return Collections.singletonList(directory);
      }, "cleanDirectory");
   }

   @Override
   public void copy(@NonNull Path source, @NonNull Path destination) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(destination, "destination is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.copy(source, destination);
      }, () -> {
         return Arrays.asList(source, destination);
      }, "copy");
   }

   @Override
   public void copyIntoDirectory(@NonNull Path source, @NonNull Path directory) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.copyIntoDirectory(source, directory);
      }, () -> {
         return Arrays.asList(source, directory);
      }, "copyIntoDirectory");
   }

   @Override
   public void move(@NonNull Path source, @NonNull Path destination) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(destination, "destination is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.move(source, destination);
      }, () -> {
         return Arrays.asList(source, destination);
      }, "move");
   }

   @Override
   public void moveIntoDirectory(@NonNull Path source, @NonNull Path directory) {
      Objects.requireNonNull(source, "source is marked non-null but is null");
      Objects.requireNonNull(directory, "directory is marked non-null but is null");
      this.operation.operate(fileHandler -> {
         fileHandler.moveIntoDirectory(source, directory);
      }, () -> {
         return Arrays.asList(source, directory);
      }, "moveIntoDirectory");
   }

   @Generated
   public OperationFileHandler(OperationFileHandler.Operation operation) {
      this.operation = operation;
   }

   @FunctionalInterface
   interface Operation {
      void operate(Consumer<FileHandler> var1, Supplier<List<Path>> var2, String var3);
   }
}
