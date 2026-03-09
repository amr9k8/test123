package com.adventnet.mfw.logging;

import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.IOException;
import java.util.logging.FileHandler;

public class ExtendedJDKFileHandler extends FileHandler {
   public ExtendedJDKFileHandler() throws IOException, SecurityException {
   }

   public ExtendedJDKFileHandler(String pattern) throws IOException, SecurityException {
      super(pattern);
   }

   public ExtendedJDKFileHandler(String pattern, boolean append) throws IOException, SecurityException {
      super(pattern, append);
   }

   public ExtendedJDKFileHandler(String pattern, int limit, int count) throws IOException, SecurityException {
      super(pattern, limit, count);
   }

   public ExtendedJDKFileHandler(String pattern, int limit, int count, boolean append) throws IOException, SecurityException {
      super(pattern, limit, count, append);
   }

   static {
      String serverHome = AppResources.SERVER_HOME;
      String logDir = serverHome + File.separator + "logs";
      File file = new File(logDir);
      if (!file.exists()) {
         file.mkdir();
      }
   }
}
