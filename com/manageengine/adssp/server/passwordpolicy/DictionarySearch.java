package com.manageengine.adssp.server.passwordpolicy;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import java.util.logging.Logger;

class DictionarySearch implements Callable<String> {
   private String fileName;
   private String words;
   private StringBuilder sb;
   private String matchedDicWord;
   private String dictWordContains;
   private String newPassword;
   private Boolean isMatched;
   private String sessionId;
   private static Logger logger = Logger.getLogger(DictionarySearch.class.getName());

   public DictionarySearch(String fileName, String dictWordContains, String pwd, String sessionId) {
      this.fileName = fileName;
      this.words = "";
      this.sb = new StringBuilder();
      this.matchedDicWord = "";
      this.dictWordContains = dictWordContains;
      this.newPassword = pwd;
      this.isMatched = false;
      this.sessionId = sessionId;
   }

   public String call() {
      try {
         BufferedReader br = new BufferedReader(new FileReader(this.fileName));
         String line = br.readLine();

         while (line != null) {
            line = line.replaceAll("\\\\", "\\\\\\\\");
            line = line.replaceAll("\\\"", "\\\\\\\"");
            line = line.replaceAll(",$", "");
            if (this.dictWordContains.equals("true")) {
               if (this.newPassword.toLowerCase().indexOf(line.toLowerCase()) != -1) {
                  this.matchedDicWord = line;
                  break;
               }
            } else if (this.newPassword.toLowerCase().equals(line.toLowerCase())) {
               this.matchedDicWord = line;
               break;
            }

            line = br.readLine();
            if (Thread.currentThread().isInterrupted()) {
               logger.log(Level.INFO, "Dictionary File read interrupted for: " + this.fileName);
               break;
            }
         }

         br.close();
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return this.matchedDicWord;
   }

   public String getMatchedWord() {
      return this.matchedDicWord;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }
}
