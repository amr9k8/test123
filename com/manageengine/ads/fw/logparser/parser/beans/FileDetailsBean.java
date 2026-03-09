package com.manageengine.ads.fw.logparser.parser.beans;

public class FileDetailsBean {
   private String fileName;
   private String lastLine = null;
   private long lineCount;

   public FileDetailsBean() {
      this(null);
   }

   public FileDetailsBean(String fileName) {
      this.fileName = fileName;
      this.lastLine = null;
      this.lineCount = 0L;
   }

   public String getFileName() {
      return this.fileName;
   }

   public void setFileName(String fileName) {
      this.fileName = fileName;
   }

   public String getLastLine() {
      return this.lastLine;
   }

   public void setLastLine(String lastLine) {
      this.lastLine = lastLine;
   }

   public long getLineCount() {
      return this.lineCount;
   }

   public void setLineCount(long lineCount) {
      this.lineCount = lineCount;
   }
}
