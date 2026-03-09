package com.zoho.toolkit.commons.file;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;

@FunctionalInterface
public interface FailureHandler {
   void validate(Exception var1, List<Path> var2, String var3);

   static FailureHandler from(@NonNull PreChecker preChecker) {
      Objects.requireNonNull(preChecker, "preChecker is marked non-null but is null");
      return (e, paths, operation) -> {
         preChecker.check(paths, operation);
      };
   }
}
