package com.adventnet.sym.common.valve;

import com.manageengine.ads.fw.onpremise.logging.logforwarder.SyslogForwardFileConfigHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.ZipUtility;
import java.io.BufferedWriter;
import java.io.CharArrayWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.TimeZone;
import java.util.zip.ZipOutputStream;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.AbstractAccessLogValve;
import org.apache.catalina.valves.AbstractAccessLogValve.AccessLogElement;
import org.apache.catalina.valves.AbstractAccessLogValve.ThreadNameElement;
import org.apache.juli.logging.Log;
import org.apache.juli.logging.LogFactory;
import org.apache.tomcat.util.ExceptionUtils;
import org.apache.tomcat.util.buf.B2CConverter;

public class CustomAccessLogValve extends AbstractAccessLogValve {
   private static final Log LOGGER = LogFactory.getLog(CustomAccessLogValve.class);
   private volatile String dateStamp = "";
   private String directory = "logs";
   protected String prefix = "access_log";
   protected boolean rotatable = true;
   protected boolean renameOnRotate = false;
   private boolean buffered = true;
   protected String suffix = "";
   protected PrintWriter writer = null;
   protected SimpleDateFormat fileDateFormatter = null;
   protected File currentLogFile = null;
   private volatile long rotationLastChecked = 0L;
   private boolean checkExists = false;
   protected String fileDateFormat = ".yyyy-MM-dd";
   protected String encoding = null;

   public String getDirectory() {
      return this.directory;
   }

   public void setDirectory(String directory) {
      this.directory = directory;
   }

   public boolean isCheckExists() {
      return this.checkExists;
   }

   public void setCheckExists(boolean checkExists) {
      this.checkExists = checkExists;
   }

   public String getPrefix() {
      return this.prefix;
   }

   public void setPrefix(String prefix) {
      this.prefix = prefix;
   }

   public boolean isRotatable() {
      return this.rotatable;
   }

   public void setRotatable(boolean rotatable) {
      this.rotatable = rotatable;
   }

   public boolean isRenameOnRotate() {
      return this.renameOnRotate;
   }

   public void setRenameOnRotate(boolean renameOnRotate) {
      this.renameOnRotate = renameOnRotate;
   }

   public boolean isBuffered() {
      return this.buffered;
   }

   public void setBuffered(boolean buffered) {
      this.buffered = buffered;
   }

   public String getSuffix() {
      return this.suffix;
   }

   public void setSuffix(String suffix) {
      this.suffix = suffix;
   }

   public String getFileDateFormat() {
      return this.fileDateFormat;
   }

   public void setFileDateFormat(String fileDateFormat) {
      String newFormat;
      if (fileDateFormat == null) {
         newFormat = "";
      } else {
         newFormat = fileDateFormat;
      }

      this.fileDateFormat = newFormat;
      synchronized (this) {
         this.fileDateFormatter = new SimpleDateFormat(newFormat, Locale.US);
         this.fileDateFormatter.setTimeZone(TimeZone.getDefault());
      }
   }

   public String getEncoding() {
      return this.encoding;
   }

   public void setEncoding(String encoding) {
      if (encoding != null && encoding.length() > 0) {
         this.encoding = encoding;
      } else {
         this.encoding = null;
      }
   }

   public synchronized void backgroundProcess() {
      if (this.getState().isAvailable() && this.getEnabled() && this.writer != null && this.buffered) {
         this.writer.flush();
      }
   }

   public void rotate() {
      if (this.rotatable) {
         long systime = System.currentTimeMillis();
         if (systime - this.rotationLastChecked > 1000L) {
            synchronized (this) {
               if (systime - this.rotationLastChecked > 1000L) {
                  this.rotationLastChecked = systime;
                  String tsDate = this.fileDateFormatter.format(new Date(systime));
                  tsDate = String.valueOf(Integer.parseInt(tsDate));
                  if (!this.dateStamp.equals("")) {
                     this.dateStamp = String.valueOf(Integer.parseInt(this.dateStamp));
                  }

                  if (!this.dateStamp.equals(tsDate)) {
                     String previousFileName = this.prefix + Integer.parseInt(this.dateStamp) + ".txt";
                     String logsDirectory = System.getProperty("server.home") + File.separator + "logs";
                     File dir = new File(logsDirectory);
                     this.makeDirectoryIfNotExist(dir);
                     File archiveDirectory = new File(dir.getAbsolutePath() + File.separator + "archive");
                     this.makeDirectoryIfNotExist(archiveDirectory);
                     File previousFile = new File(dir.getAbsolutePath() + File.separator + previousFileName);
                     if (previousFile.exists()) {
                        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy");
                        String currentYear = dateFormat.format(new Date());

                        try {
                           new Thread(
                                 new CustomAccessLogValve.ArchiveTask(
                                    archiveDirectory.getAbsolutePath(),
                                    this.prefix + Integer.parseInt(this.dateStamp) + "_" + currentYear,
                                    new File[]{previousFile}
                                 )
                              )
                              .start();
                        } catch (Exception var14) {
                           LOGGER.error(sm.getString("accessLogValve.openDirFail", new Object[]{var14.getMessage()}));
                        }
                     }

                     this.close(true);
                     this.dateStamp = tsDate;
                     this.open(false);
                  }
               }
            }
         }
      }
   }

   public void makeDirectoryIfNotExist(File fileDirectory) {
      if (!fileDirectory.exists()) {
         fileDirectory.mkdirs();
      }
   }

   public synchronized boolean rotate(String newFileName) {
      if (this.currentLogFile != null) {
         File holder = this.currentLogFile;
         this.close(false);

         try {
            holder.renameTo(new File(newFileName));
         } catch (Throwable var4) {
            ExceptionUtils.handleThrowable(var4);
            LOGGER.error(sm.getString("accessLogValve.rotateFail"), var4);
         }

         this.dateStamp = this.fileDateFormatter.format(new Date(System.currentTimeMillis()));
         if (!this.dateStamp.equals("")) {
            this.dateStamp = String.valueOf(Integer.parseInt(this.dateStamp));
         }

         this.open(true);
         return true;
      } else {
         return false;
      }
   }

   private File getLogFile(boolean useDateStamp) {
      File dir = new File(this.directory);
      if (!dir.isAbsolute()) {
         dir = new File(this.getContainer().getCatalinaBase(), this.directory);
      }

      if (!dir.mkdirs() && !dir.isDirectory()) {
         LOGGER.error(sm.getString("accessLogValve.openDirFail", new Object[]{dir}));
      }

      File pathname;
      if (useDateStamp) {
         if (!this.dateStamp.equals("")) {
            this.dateStamp = String.valueOf(Integer.parseInt(this.dateStamp));
         }

         pathname = new File(dir.getAbsoluteFile(), this.prefix + this.dateStamp + this.suffix);
      } else {
         pathname = new File(dir.getAbsoluteFile(), this.prefix + this.suffix);
      }

      File parent = pathname.getParentFile();
      if (!parent.mkdirs() && !parent.isDirectory()) {
         LOGGER.error(sm.getString("accessLogValve.openDirFail", new Object[]{parent}));
      }

      return pathname;
   }

   private void restore() {
      File newLogFile = this.getLogFile(false);
      File rotatedLogFile = this.getLogFile(true);
      if (rotatedLogFile.exists() && !newLogFile.exists() && !rotatedLogFile.equals(newLogFile)) {
         try {
            if (!rotatedLogFile.renameTo(newLogFile)) {
               LOGGER.error(sm.getString("accessLogValve.renameFail", new Object[]{rotatedLogFile, newLogFile}));
            }
         } catch (Throwable var4) {
            ExceptionUtils.handleThrowable(var4);
            LOGGER.error(sm.getString("accessLogValve.renameFail", new Object[]{rotatedLogFile, newLogFile}), var4);
         }
      }
   }

   private synchronized void close(boolean rename) {
      if (this.writer != null) {
         this.writer.flush();
         this.writer.close();
         if (rename && this.renameOnRotate) {
            File newLogFile = this.getLogFile(true);
            if (!newLogFile.exists()) {
               try {
                  if (!this.currentLogFile.renameTo(newLogFile)) {
                     LOGGER.error(sm.getString("accessLogValve.renameFail", new Object[]{this.currentLogFile, newLogFile}));
                  }
               } catch (Throwable var4) {
                  ExceptionUtils.handleThrowable(var4);
                  LOGGER.error(sm.getString("accessLogValve.renameFail", new Object[]{this.currentLogFile, newLogFile}), var4);
               }
            } else {
               LOGGER.error(sm.getString("accessLogValve.alreadyExists", new Object[]{this.currentLogFile, newLogFile}));
            }
         }

         this.writer = null;
         this.dateStamp = "";
         this.currentLogFile = null;
      }
   }

   protected AccessLogElement createAccessLogElement(char pattern) {
      return (AccessLogElement)(pattern == 'I' ? new CustomAccessLogValve.ThreadIDAndNameElement() : super.createAccessLogElement(pattern));
   }

   public void log(CharArrayWriter message) {
      this.rotate();
      if (this.checkExists) {
         synchronized (this) {
            if (this.currentLogFile != null && !this.currentLogFile.exists()) {
               try {
                  this.close(false);
               } catch (Throwable var9) {
                  ExceptionUtils.handleThrowable(var9);
                  LOGGER.info(sm.getString("accessLogValve.closeFail"), var9);
               }

               this.dateStamp = this.fileDateFormatter.format(new Date(System.currentTimeMillis()));
               if (!this.dateStamp.equals("")) {
                  this.dateStamp = String.valueOf(Integer.parseInt(this.dateStamp));
               }

               this.open(true);
            }
         }
      }

      try {
         synchronized (this) {
            if (this.writer != null) {
               message.writeTo(this.writer);
               this.writer.println("");
               if (!this.buffered) {
                  this.writer.flush();
               }
            }
         }
      } catch (IOException var8) {
         LOGGER.warn(sm.getString("accessLogValve.writeFail", new Object[]{message.toString()}), var8);
      }

      SyslogForwardFileConfigHandler instance = SyslogForwardFileConfigHandler.getInstance();
      ArrayList<?> arr = instance.getForwarderMap();
      if (arr != null) {
         for (HashMap map : arr) {
            if (map.get("IS_ENABLED").equals("true") && map.get("ACCESS_LOGS").equals("true")) {
               HashMap<String, String> msgMap = new HashMap<>();
               msgMap.put("MESSAGE", message.toString());
               instance.initiateForwarding((String)map.get("FORWARDER_NAME"), msgMap, map);
            }
         }
      }
   }

   protected synchronized void open(boolean append) {
      File pathname = this.getLogFile(this.rotatable && !this.renameOnRotate);
      Charset charset = null;
      if (this.encoding != null) {
         try {
            charset = B2CConverter.getCharset(this.encoding);
         } catch (UnsupportedEncodingException var6) {
            LOGGER.error(sm.getString("accessLogValve.unsupportedEncoding", new Object[]{this.encoding}), var6);
         }
      }

      if (charset == null) {
         charset = StandardCharsets.ISO_8859_1;
      }

      try {
         this.writer = new PrintWriter(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(pathname, append), charset), 128000), false);
         this.currentLogFile = pathname;
      } catch (IOException var5) {
         this.writer = null;
         this.currentLogFile = null;
         LOGGER.error(sm.getString("accessLogValve.openFail", new Object[]{pathname}), var5);
      }
   }

   protected synchronized void startInternal() throws LifecycleException {
      String format = this.getFileDateFormat();
      this.fileDateFormatter = new SimpleDateFormat(format, Locale.US);
      this.fileDateFormatter.setTimeZone(TimeZone.getDefault());
      this.dateStamp = this.fileDateFormatter.format(new Date(System.currentTimeMillis()));
      if (!this.dateStamp.equals("")) {
         this.dateStamp = String.valueOf(Integer.parseInt(this.dateStamp));
      }

      if (this.rotatable && this.renameOnRotate) {
         this.restore();
      }

      this.open(true);
      super.startInternal();
   }

   protected synchronized void stopInternal() throws LifecycleException {
      super.stopInternal();
      this.close(false);
   }

   public static class ArchiveTask implements Runnable {
      String archiveDirectoryPath = "";
      String suffix = "";
      File[] previousFilesList = null;

      public ArchiveTask(String archiveDirectoryPath, String suffix, File[] previousFile) {
         this.archiveDirectoryPath = archiveDirectoryPath;
         this.previousFilesList = previousFile;
         this.suffix = suffix;
      }

      public String getArchiveDirectoryPath() {
         return this.archiveDirectoryPath;
      }

      public String getSuffix() {
         return this.suffix;
      }

      public File[] getPreviousFile() {
         return this.previousFilesList;
      }

      // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
      // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
      @Override
      public void run() {
         FileOutputStream fileOutputStream = null;
         ZipOutputStream zipOutputStream = null;
         boolean isArchiveDone = false;
         boolean var15 = false /* VF: Semaphore variable */;

         label139: {
            try {
               var15 = true;
               String var18 = this.getArchiveDirectoryPath() + File.separator + this.getSuffix();
               fileOutputStream = new FileOutputStream(var18 + ".zip");
               zipOutputStream = new ZipOutputStream(fileOutputStream);
               ZipUtility.compressFiles("logs", zipOutputStream, this.getPreviousFile());
               isArchiveDone = true;
               var15 = false;
               break label139;
            } catch (Exception var16) {
               isArchiveDone = false;
               CustomAccessLogValve.LOGGER.error(CustomAccessLogValve.sm.getString("accessLogValve.zipFile"));
               var15 = false;
            } finally {
               if (var15) {
                  CommonUtil.closeResources(new Object[]{zipOutputStream, fileOutputStream});
                  if (isArchiveDone && this.previousFilesList != null && this.previousFilesList.length > 0) {
                     for (File file : this.previousFilesList) {
                        if (file.exists()) {
                           file.delete();
                        }
                     }
                  }
               }
            }

            CommonUtil.closeResources(new Object[]{zipOutputStream, fileOutputStream});
            if (isArchiveDone && this.previousFilesList != null && this.previousFilesList.length > 0) {
               for (File filex : this.previousFilesList) {
                  if (filex.exists()) {
                     filex.delete();
                  }
               }
            }

            return;
         }

         CommonUtil.closeResources(new Object[]{zipOutputStream, fileOutputStream});
         if (isArchiveDone && this.previousFilesList != null && this.previousFilesList.length > 0) {
            for (File filexx : this.previousFilesList) {
               if (filexx.exists()) {
                  filexx.delete();
               }
            }
         }
      }
   }

   private static class ThreadIDAndNameElement extends ThreadNameElement {
      protected ThreadIDAndNameElement() {
      }

      public void addElement(CharArrayWriter buf, Date date, Request request, Response response, long time) {
         StringBuilder message = new StringBuilder();
         message.append('[').append(Thread.currentThread().getId()).append(']').append(' ');
         buf.append(message);
         super.addElement(buf, date, request, response, time);
      }
   }
}
