package com.zoho.toolkit.commons.file;

import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import lombok.NonNull;

public interface FileHandler {
   void createFileWithDirectories(@NonNull Path var1);

   void delete(@NonNull Path var1);

   void cleanDirectory(@NonNull Path var1);

   void copy(@NonNull Path var1, @NonNull Path var2);

   void copyIntoDirectory(@NonNull Path var1, @NonNull Path var2);

   void move(@NonNull Path var1, @NonNull Path var2);

   void moveIntoDirectory(@NonNull Path var1, @NonNull Path var2);

   default FileHandler withFallback(@NonNull FileHandler fallbackFileHandler, long duration, TimeUnit timeUnit, @NonNull FailureHandler failureHandler) {
      Objects.requireNonNull(fallbackFileHandler, "fallbackFileHandler is marked non-null but is null");
      Objects.requireNonNull(failureHandler, "failureHandler is marked non-null but is null");
      return new OperationFileHandler((consumer, paths, operation) -> {
         try {
            consumer.accept(this);
         } catch (Exception var12) {
            try {
               Thread.sleep(timeUnit.toMillis(duration));
            } catch (InterruptedException var11) {
            }

            failureHandler.validate(var12, paths.get(), operation);
            consumer.accept(fallbackFileHandler);
         }
      });
   }

   static FileHandler withPreCheck(@NonNull PreChecker prechecker, @NonNull FileHandler fileHandler) {
      Objects.requireNonNull(prechecker, "prechecker is marked non-null but is null");
      Objects.requireNonNull(fileHandler, "fileHandler is marked non-null but is null");
      return new OperationFileHandler((consumer, paths, operation) -> {
         prechecker.check(paths.get(), operation);
         consumer.accept(fileHandler);
      });
   }
}
