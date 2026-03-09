package com.zoho.waf.util;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.utils.IOUtils;

public class TarUtil {
   public static void unTarFile(String tarFile, File destFile) throws IOException {
      FileInputStream fis = null;
      GZIPInputStream gzipis = null;
      TarArchiveInputStream tis = null;

      try {
         fis = new FileInputStream(tarFile);
         gzipis = new GZIPInputStream(new BufferedInputStream(fis));
         tis = new TarArchiveInputStream(gzipis);
         TarArchiveEntry tarEntry = null;

         while ((tarEntry = tis.getNextTarEntry()) != null) {
            if (!tarEntry.isDirectory()) {
               File outputFile = new File(destFile + File.separator + tarEntry.getName());
               outputFile.getParentFile().mkdirs();
               IOUtils.copy(tis, new FileOutputStream(outputFile));
            }
         }
      } finally {
         IOUtil.closeSilently(tis);
         IOUtil.closeSilently(gzipis);
         IOUtil.closeSilently(fis);
      }
   }
}
