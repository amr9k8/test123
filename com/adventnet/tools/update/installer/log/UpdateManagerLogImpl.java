package com.adventnet.tools.update.installer.log;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Properties;

public class UpdateManagerLogImpl implements UpdateManagerLogInterface {
   private static final String LOG_CONTINUED_STR = " ~~~~~~~~~~~~~~~ Logging continued ~~~~~~~~~~~~~~~ ";
   protected String HEADER = null;
   protected static String c_line_separator = null;
   protected String logDirectory = "logs";
   protected String logFileName = "updatemanagerlog.txt";
   protected String currentLogFileName = null;
   protected int maxFileCount = 10;
   protected int maxLinesInFile = 10000;
   protected int lineCountInCurrentFile = 0;
   protected int cacheLineCount = 0;
   protected int maxLinesInMemory = 0;
   protected boolean useTimeStamp = true;
   protected String[] m_lines = null;
   LogFileUtil nfu;
   private LogPrintWriter fileWriter = null;
   private int date;
   private int month;
   private int year;
   private static PrintWriter logWriter = null;

   public UpdateManagerLogImpl() {
   }

   public UpdateManagerLogImpl(String log_dir, String filename, int max_file_number, int max_lines_in_file, int max_lines_in_memory, boolean use_timestamps) {
      Properties prop = new Properties();
      prop.setProperty("FileName", filename);
      prop.setProperty("MaxLines", "" + max_lines_in_file);
      prop.setProperty("FileCount", "" + max_file_number);
      prop.setProperty("MaxLinesCached", "" + max_lines_in_memory);
      prop.setProperty("LogsDirectory", log_dir);
      prop.setProperty("UseTimeStamp", "" + use_timestamps);
      this.init(prop);
   }

   @Override
   public void init(Properties prop) {
      String str = null;
      if ((str = prop.getProperty("FileName")) != null) {
         this.logFileName = str;
      }

      if ((str = prop.getProperty("MaxLines")) != null) {
         this.maxLinesInFile = Integer.parseInt(str);
      }

      if ((str = prop.getProperty("FileCount")) != null) {
         this.maxFileCount = Integer.parseInt(str);
      }

      if ((str = prop.getProperty("MaxLinesCached")) != null) {
         this.maxLinesInMemory = Integer.parseInt(str);
      }

      if ((str = prop.getProperty("LogsDirectory")) != null) {
         this.logDirectory = UpdateManagerUtil.getHomeDirectory() + "/" + str;
      }

      if ((str = prop.getProperty("UseTimeStamp")) != null) {
         this.useTimeStamp = new Boolean(str);
      }

      this.m_lines = new String[this.maxLinesInMemory];
      if (c_line_separator == null) {
         c_line_separator = System.getProperty("line.separator");
         if (c_line_separator == null) {
            c_line_separator = "\n";
         }
      }

      this.currentLogFileName = this.logFileName;
      this.assignDay();
      this.setTheStartUpValues();
      this.createFileWriter();
   }

   private void createFileWriter() {
      try {
         if (this.fileWriter != null) {
            this.fileWriter.close();
         }

         this.fileWriter = new LogPrintWriter(new FileOutputStream(this.logDirectory + "/" + this.currentLogFileName), true);
         this.howManyToDelete();
      } catch (Exception var2) {
         System.err.println("LogFileWriter: error opening " + this.currentLogFileName + ":" + var2);
         var2.printStackTrace();
      }
   }

   @Override
   public void log(String message) {
      String timestamp = " ";
      if (this.useTimeStamp) {
         timestamp = this.getTimeStamp();
      }

      message = timestamp + message;
      if (this.maxLinesInMemory > 0) {
         if (this.cacheLineCount < this.maxLinesInMemory) {
            this.m_lines[this.cacheLineCount] = message;
            this.cacheLineCount++;
         } else {
            this.flush();
            this.m_lines[this.cacheLineCount] = message;
            this.cacheLineCount++;
         }
      } else {
         if (this.lineCountInCurrentFile >= this.maxLinesInFile) {
            this.lineCountInCurrentFile = 0;
            this.changeFile();
         }

         if (this.checkDay()) {
            this.logOne(this.getDayStartMessage());
         }

         this.logOne(message);
         this.flushFileContents();
      }
   }

   private void flushFileContents() {
      this.fileWriter.flush();
   }

   private void logOne(String message) {
      String message_ts_ind_eol = message + c_line_separator;

      try {
         this.fileWriter.write(message_ts_ind_eol, 0, message_ts_ind_eol.length());
         this.lineCountInCurrentFile++;
      } catch (Exception var4) {
         System.err.println("LogFileWriter: error closing " + this.currentLogFileName + ":" + var4);
         var4.printStackTrace();
      }
   }

   private void changeFile() {
      String name = this.nfu.getFileNext(this.currentLogFileName);

      try {
         if (name.equalsIgnoreCase("INVALID_FORMAT")) {
            throw new Exception();
         }

         this.currentLogFileName = name;
      } catch (Exception var4) {
         System.err.println("Invalid Format for log files ");
      }

      this.createFileWriter();
      String timestamp = this.getTimeStamp();
      String tempmessage = timestamp + " ~~~~~~~~~~~~~~~ Logging continued ~~~~~~~~~~~~~~~ ";
      this.logOne(tempmessage);
      this.logOne(timestamp);
      this.flushFileContents();
   }

   @Override
   public void log(String message, int level) {
      this.log(message);
   }

   @Override
   public void fail(String message) {
      this.log(message);
   }

   @Override
   public void fail(String message, Throwable exception) {
      this.flush();
      if (this.checkDay()) {
         this.logOne(this.getDayStartMessage());
      }

      this.fileWriter.lineCount = 1;
      exception.printStackTrace(this.fileWriter);
      this.lineCountInCurrentFile = this.lineCountInCurrentFile + this.fileWriter.lineCount;
      this.flushFileContents();
   }

   private void setTheStartUpValues() {
      File dir = new File(this.logDirectory);
      dir.mkdirs();
      this.nfu = new LogFileUtil(dir);
      String f_name = this.nfu.getFileMax(this.logFileName);

      try {
         if (f_name == null || f_name.equalsIgnoreCase("INVALID_FORMAT")) {
            throw new Exception();
         }

         if (f_name.equalsIgnoreCase("NOT_PRESENT")) {
            this.currentLogFileName = this.logFileName;
         } else {
            this.currentLogFileName = this.nfu.getFileNext(f_name);
         }
      } catch (Exception var4) {
         System.err.println(" Directory Not Present or Invalid Format " + var4.toString());
      }
   }

   private void howManyToDelete() {
      int numFiles = this.nfu.getFileCount(this.logFileName);

      try {
         if (numFiles == -1 || numFiles == -2) {
            throw new Exception();
         }
      } catch (Exception var3) {
         System.err.println(" Directory Not Present or Invalid Format " + var3.toString());
      }

      String name = this.logFileName;
      if (numFiles > this.maxFileCount) {
         while (numFiles > this.maxFileCount) {
            if (this.deleteFile(name)) {
               name = this.nfu.getFileNext(name);
            } else {
               name = this.nfu.getFileNext(name);
            }

            numFiles = this.nfu.getFileCount(this.logFileName);
            if (this.nfu.getFileIndex(name) > this.nfu.getFileIndex(this.nfu.getFileMax(this.logFileName))) {
               break;
            }
         }
      }
   }

   private boolean deleteFile(String fileName) {
      File dir = new File(this.logDirectory);
      File f_delete = new File(dir, fileName);

      try {
         if (f_delete.exists()) {
            if (f_delete.delete()) {
               return true;
            }

            return false;
         }
      } catch (Exception var5) {
         System.err.println("Exception in deletion of log files" + var5.toString());
      }

      return false;
   }

   private String getDayStartMessage() {
      Calendar cal = Calendar.getInstance();
      return "Messages on ********" + DateFormat.getDateInstance(0).format(cal.getTime()) + "********";
   }

   protected String getTimeStamp() {
      Calendar curr_calendar = Calendar.getInstance();
      String time_stamp = null;
      int hour = curr_calendar.get(11);
      String hour_str = this.add0(hour);
      int minute = curr_calendar.get(12);
      String minute_str = this.add0(minute);
      int second = curr_calendar.get(13);
      String second_str = this.add0(second);
      int millisecond = curr_calendar.get(14);
      String millisecond_str = this.add00(millisecond);
      time_stamp = hour_str + ":" + minute_str + ":" + second_str + ":" + millisecond_str;
      return time_stamp + " ";
   }

   private String add0(int n) {
      return n < 10 ? "0" + n : "" + n;
   }

   private String add00(int n) {
      if (n < 10) {
         return "00" + n;
      } else {
         return n < 100 ? "0" + n : "" + n;
      }
   }

   private boolean checkDay() {
      Calendar cal = Calendar.getInstance();
      if (cal.get(1) <= this.year && cal.get(2) <= this.month && cal.get(5) <= this.date) {
         return false;
      } else {
         this.date = cal.get(5);
         this.month = cal.get(2) + 1;
         this.year = cal.get(1);
         return true;
      }
   }

   private synchronized void flush() {
      if (this.cacheLineCount != 0) {
         if (this.lineCountInCurrentFile >= this.maxLinesInFile) {
            this.lineCountInCurrentFile = 0;
            this.changeFile();
         }

         for (int i = 0; i < this.m_lines.length; i++) {
            if (this.checkDay()) {
               this.logOne(this.getDayStartMessage());
            }

            if (this.m_lines[i] != null) {
               this.logOne(this.m_lines[i]);
            }
         }

         this.m_lines = new String[this.maxLinesInMemory];
         this.flushFileContents();
         this.cacheLineCount = 0;
      }
   }

   private void assignDay() {
      Calendar cal = Calendar.getInstance();
      this.date = cal.get(5);
      this.month = cal.get(2) + 1;
      this.year = cal.get(1);
   }

   @Override
   public String getString(String text) {
      return CommonUtil.getString(text);
   }

   @Override
   public void close() {
      try {
         if (this.fileWriter != null) {
            this.fileWriter.close();
         }
      } catch (Exception var2) {
      }
   }
}
