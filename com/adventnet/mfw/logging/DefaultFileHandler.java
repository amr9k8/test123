package com.adventnet.mfw.logging;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.io.Writer;
import java.security.AccessController;
import java.security.PrivilegedAction;
import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.ErrorManager;
import java.util.logging.Filter;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import org.apache.juli.OneLineFormatter;

public class DefaultFileHandler extends Handler {
   public static final int DEFAULT_MAX_DAYS = -1;
   private static final ExecutorService DELETE_FILES_SERVICE = Executors.newSingleThreadExecutor(new ThreadFactory() {
      private static final String NAME_PREFIX = "FileHandlerLogFilesCleaner-";
      private final boolean isSecurityEnabled;
      private final ThreadGroup group;
      private final AtomicInteger threadNumber = new AtomicInteger(1);

      {
         SecurityManager s = System.getSecurityManager();
         if (s == null) {
            this.isSecurityEnabled = false;
            this.group = Thread.currentThread().getThreadGroup();
         } else {
            this.isSecurityEnabled = true;
            this.group = s.getThreadGroup();
         }
      }

      @Override
      public Thread newThread(Runnable r) {
         ClassLoader loader = Thread.currentThread().getContextClassLoader();

         Thread var4;
         try {
            if (this.isSecurityEnabled) {
               AccessController.doPrivileged((PrivilegedAction<Void>)(() -> {
                  Thread.currentThread().setContextClassLoader(this.getClass().getClassLoader());
                  return null;
               }));
            } else {
               Thread.currentThread().setContextClassLoader(this.getClass().getClassLoader());
            }

            Thread t = new Thread(this.group, r, "FileHandlerLogFilesCleaner-" + this.threadNumber.getAndIncrement());
            t.setDaemon(true);
            var4 = t;
         } finally {
            if (this.isSecurityEnabled) {
               AccessController.doPrivileged((PrivilegedAction<Void>)(() -> {
                  Thread.currentThread().setContextClassLoader(loader);
                  return null;
               }));
            } else {
               Thread.currentThread().setContextClassLoader(loader);
            }
         }

         return var4;
      }
   });
   private volatile String date = "";
   private String directory;
   private String prefix;
   private String suffix;
   private boolean rotatable = true;
   private int maxDays;
   private volatile DefaultFileHandler.MeteredPrintWriter writer = null;
   protected final ReadWriteLock writerLock = new ReentrantReadWriteLock();
   private int bufferSize = -1;
   private long limit;
   private HandlerInfo info;

   public DefaultFileHandler() {
      this(null, null, null, -1);
   }

   public DefaultFileHandler(String directory, String prefix, String suffix) {
      this(directory, prefix, suffix, -1);
   }

   public DefaultFileHandler(String directory, String prefix, String suffix, int maxDays) {
      this.directory = directory;
      this.prefix = prefix;
      this.suffix = suffix;
      this.maxDays = maxDays;
      this.configure();
      this.openWriter();
      this.clean();
   }

   @Override
   public void publish(LogRecord record) {
      if (this.isLoggable(record)) {
         Timestamp ts = new Timestamp(System.currentTimeMillis());
         String tsDate = ts.toString().substring(0, 10);
         this.writerLock.readLock().lock();

         try {
            if (this.needToRotateForDate(tsDate)) {
               this.rotateForDate(tsDate);
            } else if (this.needToRotateForSize()) {
               this.rotateForSize(tsDate);
            }

            String result;
            try {
               result = this.getFormatter().format(record);
            } catch (Exception var11) {
               this.reportError(null, var11, 5);
               return;
            }

            try {
               if (this.writer != null) {
                  this.writer.write(result);
                  if (this.bufferSize < 0) {
                     this.writer.flush();
                  }
               } else {
                  this.reportError("FileHandler is closed or not yet initialized, unable to log [" + result + "]", null, 1);
               }
            } catch (Exception var10) {
               this.reportError(null, var10, 1);
               return;
            }
         } finally {
            this.writerLock.readLock().unlock();
         }
      }
   }

   private void rotateForSize(String tsDate) {
      this.writerLock.readLock().unlock();
      this.writerLock.writeLock().lock();

      try {
         if (this.fastCheckRotate(tsDate)) {
            this.closeWriter();
            this.date = tsDate;
            this.rotateLogFiles();
            this.openWriter();
         }
      } finally {
         this.writerLock.readLock().lock();
         this.writerLock.writeLock().unlock();
      }
   }

   private void rotateLogFiles() {
      if (this.rotatable) {
         File dir = new File(this.directory).getAbsoluteFile();
         String actualFileNamePrefix = this.prefix + this.date;
         File[] filesInLogDir = dir.listFiles((d, name) -> {
            return name != null && name.startsWith(actualFileNamePrefix + "_") && name.endsWith(this.suffix);
         });
         if (filesInLogDir != null && filesInLogDir.length != 0) {
            Arrays.sort(filesInLogDir, Comparator.comparing(File::getName).reversed());
            int noOfFilesToRotate = filesInLogDir.length + 1 - this.info.getMaxFilesPerDay() + 1;
            if (noOfFilesToRotate > 0) {
               for (int i = 0; i < noOfFilesToRotate; i++) {
                  LocalTime currentTime = LocalTime.now();
                  String rotatableLogFileName;
                  if (noOfFilesToRotate > 1) {
                     rotatableLogFileName = actualFileNamePrefix
                        + "-"
                        + currentTime.getHour()
                        + "-"
                        + currentTime.getMinute()
                        + "-"
                        + currentTime.getSecond()
                        + "-"
                        + currentTime.getNano()
                        + this.suffix;
                  } else {
                     rotatableLogFileName = actualFileNamePrefix
                        + "-"
                        + currentTime.getHour()
                        + "-"
                        + currentTime.getMinute()
                        + "-"
                        + currentTime.getSecond()
                        + this.suffix;
                  }

                  filesInLogDir[i].renameTo(new File(dir, rotatableLogFileName));
                  this.submitFileForArchive(rotatableLogFileName);
               }

               File[] newFilesInLogDir = new File[filesInLogDir.length - noOfFilesToRotate];
               System.arraycopy(filesInLogDir, noOfFilesToRotate, newFilesInLogDir, 0, this.info.getMaxFilesPerDay() - 1 - 1);
               filesInLogDir = newFilesInLogDir;
            }

            noOfFilesToRotate = filesInLogDir.length;
            int i = noOfFilesToRotate;

            for (int j = 0; i > 0; j++) {
               filesInLogDir[j].renameTo(new File(dir, actualFileNamePrefix + "_" + (i + 1) + this.suffix));
               i--;
            }
         }

         File[] filesInLogDirWithTimestamp = dir.listFiles((d, name) -> {
            return name != null && name.startsWith(actualFileNamePrefix + "-") && name.endsWith(this.suffix);
         });
         if (filesInLogDirWithTimestamp != null) {
            Arrays.stream(filesInLogDirWithTimestamp).map(File::getName).forEach(this::submitFileForArchive);
         }

         new File(dir, actualFileNamePrefix + this.suffix).renameTo(new File(dir, actualFileNamePrefix + "_1" + this.suffix));
      }
   }

   private void submitFileForArchive(String fileName) {
      DELETE_FILES_SERVICE.submit(() -> {
         try {
            LogsArchiver.archiveOrDeleteLogs(this.info, fileName);
         } catch (Exception var3) {
            this.reportError(var3.getMessage(), var3, 0);
         }
      });
   }

   private void rotateForDate(String tsDate) {
      this.writerLock.readLock().unlock();
      this.writerLock.writeLock().lock();

      try {
         if (this.fastCheckRotate(tsDate)) {
            this.closeWriter();
            this.date = tsDate;
            this.openWriter();
            this.clean();
         }
      } finally {
         this.writerLock.readLock().lock();
         this.writerLock.writeLock().unlock();
      }
   }

   private boolean fastCheckRotate(String tsDate) {
      return !this.date.equals(tsDate) || this.writer.written >= this.limit;
   }

   private boolean needToRotateForDate(String tsDate) {
      return this.rotatable && !this.date.equals(tsDate);
   }

   private boolean needToRotateForSize() {
      return this.rotatable && this.writer.written >= this.limit;
   }

   @Override
   public void close() {
      this.closeWriter();
   }

   protected void closeWriter() {
      this.writerLock.writeLock().lock();

      try {
         if (this.writer != null) {
            this.writer.write(this.getFormatter().getTail(this));
            this.writer.flush();
            this.writer.close();
            this.writer = null;
            this.date = "";
            return;
         }
      } catch (Exception var5) {
         this.reportError(null, var5, 3);
         return;
      } finally {
         this.writerLock.writeLock().unlock();
      }
   }

   @Override
   public void flush() {
      this.writerLock.readLock().lock();

      try {
         if (this.writer != null) {
            this.writer.flush();
            return;
         }
      } catch (Exception var5) {
         this.reportError(null, var5, 2);
         return;
      } finally {
         this.writerLock.readLock().unlock();
      }
   }

   private void configure() {
      Timestamp ts = new Timestamp(System.currentTimeMillis());
      String tsString = ts.toString().substring(0, 19);
      this.date = tsString.substring(0, 10);
      String className = this.getClass().getName();
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      this.rotatable = Boolean.parseBoolean(this.getProperty(className + ".rotatable", "true"));
      if (this.directory == null) {
         this.directory = this.getProperty(className + ".directory", "logs");
      }

      if (this.prefix == null) {
         this.prefix = this.getProperty(className + ".prefix", "juli.");
      }

      if (this.suffix == null) {
         this.suffix = this.getProperty(className + ".suffix", ".log");
      }

      boolean shouldCheckForRedundantSeparator = !this.rotatable && !this.prefix.isEmpty() && !this.suffix.isEmpty();
      if (shouldCheckForRedundantSeparator && this.prefix.charAt(this.prefix.length() - 1) == this.suffix.charAt(0)) {
         this.suffix = this.suffix.substring(1);
      }

      String sMaxDays = this.getProperty(className + ".maxDays", String.valueOf(-1));
      if (this.maxDays <= 0) {
         try {
            this.maxDays = Integer.parseInt(sMaxDays);
         } catch (NumberFormatException var23) {
         }
      }

      String sBufferSize = this.getProperty(className + ".bufferSize", String.valueOf(this.bufferSize));

      try {
         this.bufferSize = Integer.parseInt(sBufferSize);
      } catch (NumberFormatException var22) {
      }

      String encoding = this.getProperty(className + ".encoding", null);
      if (encoding != null && encoding.length() > 0) {
         try {
            this.setEncoding(encoding);
         } catch (UnsupportedEncodingException var21) {
         }
      }

      this.setLevel(Level.parse(this.getProperty(className + ".level", "" + Level.ALL)));
      String filterName = this.getProperty(className + ".filter", null);
      if (filterName != null) {
         try {
            this.setFilter((Filter)cl.loadClass(filterName).getConstructor().newInstance());
         } catch (Exception var20) {
         }
      }

      String formatterName = this.getProperty(className + ".formatter", null);
      if (formatterName != null) {
         try {
            this.setFormatter((Formatter)cl.loadClass(formatterName).getConstructor().newInstance());
         } catch (Exception var19) {
            this.setFormatter(new OneLineFormatter());
         }
      } else {
         this.setFormatter(new OneLineFormatter());
      }

      this.setErrorManager(new ErrorManager());
      String limitName = this.getProperty(className + ".limit", this.getProperty("java.util.logging.FileHandler.limit", "67108864"));
      this.limit = Long.parseLong(limitName);
      String archiveDir = this.getProperty(className + ".archive.dir", "../logs/archive/");
      String logDir = this.getProperty(className + ".directory", "../logs");
      String handlerPreFix = this.getProperty(className + ".prefix", "juli.");
      String handlerSuffix = this.getProperty(className + ".suffix", ".log");
      boolean isArchiveEnabled = Boolean.parseBoolean(this.getProperty(className + ".archive.enable", "false"));
      int days = Integer.parseInt(this.getProperty(className + ".archive.interval", "5"));
      int maxFilesPerDay = Integer.parseInt(this.getProperty(className + ".perday", "3"));
      this.info = new HandlerInfo(className, handlerPreFix, handlerSuffix, logDir, archiveDir, days, isArchiveEnabled, maxFilesPerDay);
      LogsArchiver.addHandlerInfo(this.info);
   }

   private String getProperty(String name, String defaultValue) {
      String value = LogManager.getLogManager().getProperty(name);
      if (value == null) {
         value = defaultValue;
      } else {
         value = value.trim();
      }

      return value;
   }

   protected void openWriter() {
      File dir = new File(this.directory);
      if (!dir.mkdirs() && !dir.isDirectory()) {
         this.reportError("Unable to create [" + dir + "]", null, 4);
         this.writer = null;
      } else {
         this.writerLock.writeLock().lock();
         FileOutputStream fos = null;
         OutputStream os = null;

         try {
            String actualFileNamePrefix = this.prefix + (this.rotatable ? this.date : "");
            File pathname = new File(dir, actualFileNamePrefix + this.suffix);
            if (dir.mkdirs() || dir.isDirectory()) {
               String encoding = this.getEncoding();
               fos = new FileOutputStream(pathname, true);
               os = (OutputStream)(this.bufferSize > 0 ? new BufferedOutputStream(fos, this.bufferSize) : fos);
               this.writer = new DefaultFileHandler.MeteredPrintWriter(
                  encoding != null ? new OutputStreamWriter(os, encoding) : new OutputStreamWriter(os), false, pathname.length()
               );
               this.writer.write(this.getFormatter().getHead(this));
               return;
            }

            this.reportError("Unable to create [" + dir + "]", null, 4);
            this.writer = null;
         } catch (Exception var14) {
            this.reportError(null, var14, 4);
            this.writer = null;
            if (fos != null) {
               try {
                  fos.close();
               } catch (IOException var13) {
               }
            }

            if (os != null) {
               try {
                  os.close();
               } catch (IOException var12) {
               }

               return;
            }

            return;
         } finally {
            this.writerLock.writeLock().unlock();
         }
      }
   }

   private void clean() {
      DELETE_FILES_SERVICE.submit(() -> {
         try {
            FilenameFilter filter = (d, name) -> {
               return name != null && name.startsWith(this.prefix + (this.rotatable ? this.date : ""));
            };
            LogsArchiver.archiveLogs(this.info, filter);
         } catch (Exception var2) {
            this.reportError(var2.getMessage(), var2, 0);
         }
      });
   }

   private static final class MeteredPrintWriter {
      private final PrintWriter printWriter;
      long written;

      public MeteredPrintWriter(Writer out, boolean autoFlush, long length) {
         this.printWriter = new PrintWriter(out, autoFlush);
         this.written = length;
      }

      public void write(String result) {
         this.printWriter.write(result);
         this.written = this.written + result.length();
      }

      public void flush() {
         this.printWriter.flush();
      }

      public void close() {
         this.printWriter.close();
      }
   }
}
