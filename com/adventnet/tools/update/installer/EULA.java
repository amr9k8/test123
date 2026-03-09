package com.adventnet.tools.update.installer;

import java.nio.file.Path;

public class EULA {
   private Path eulaPath;
   private EULA.EULAConstants eulaConstant;

   public void setEULAPath(Path eulaPath) {
      this.eulaPath = eulaPath;
   }

   public Path getEULAPath() {
      return this.eulaPath;
   }

   public EULA.EULAConstants getEULAConstant() {
      return this.eulaConstant;
   }

   public void setEULAConstant(EULA.EULAConstants eulaConstant) {
      this.eulaConstant = eulaConstant;
   }

   public static enum EULAConstants {
      EULA_FILE_MODIFIED("EULA01", "The license agreement is shown to the user as the terms are modified. "),
      EULA_FILE_UNMODIFIED("EULA02", "As the terms of the license agreement is not modified, skipping the EULA consent. "),
      EULA_FILE_ADDED("EULA03", "License agreement is added and displayed to the user.");

      private String code;
      private String message;

      private EULAConstants(String code, String message) {
         this.code = code;
         this.message = message;
      }

      public String getCode() {
         return this.code;
      }

      public String getMessage() {
         return this.message;
      }
   }
}
