package com.zoho.toolkit.commons.file;

import java.nio.file.Path;
import java.util.List;

@FunctionalInterface
public interface PreChecker {
   void check(List<Path> var1, String var2);

   default PreChecker andThen(PreChecker secondaryCheck) {
      return (paths, operation) -> {
         this.check(paths, operation);
         secondaryCheck.check(paths, operation);
      };
   }
}
