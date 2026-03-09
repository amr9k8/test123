package com.zoho.waf.core.util;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

public class CoreFileUtil {
   private static final String UID = UUID.randomUUID().toString().replace('-', '_');
   private static final AtomicInteger COUNTER = new AtomicInteger(0);
   public static String tempDirectory = System.getProperty("java.io.tmpdir");
   public static final String TEMP_FILE_UPLOAD_DIR = "waf_fileupload";
   public static final Logger LOGGER = Logger.getLogger(CoreFileUtil.class.getName());

   public static File getWAFStreamProcessingTempFile(String prefix) {
      File tempDir = getWAFFileUploadTempDirectory();
      String tempFileName = String.format(prefix + "_%s_%s.tmp", UID, getUniqueId());
      return new File(tempDir, tempFileName);
   }

   public static File getWAFFileUploadTempDirectory() {
      File file = new File(tempDirectory, "waf_fileupload");
      if (!file.exists()) {
         file.mkdirs();
      }

      return file;
   }

   private static String getUniqueId() {
      int limit = 100000000;
      int current = COUNTER.getAndIncrement();
      String id = Integer.toString(current);
      if (current < 100000000) {
         id = ("00000000" + id).substring(id.length());
      }

      return id;
   }
}
