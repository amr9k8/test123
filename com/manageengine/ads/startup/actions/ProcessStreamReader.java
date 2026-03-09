package com.manageengine.ads.startup.actions;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;

public class ProcessStreamReader extends Thread {
   private InputStream in;
   private PrintStream out;
   private String exitMessage;

   public ProcessStreamReader(InputStream in, PrintStream out) {
      this.in = in;
      this.out = out;
   }

   public String getExitMessage() {
      return this.exitMessage;
   }

   @Override
   public void run() {
      try {
         BufferedReader br = new BufferedReader(new InputStreamReader(this.in));

         String line;
         while ((line = br.readLine()) != null) {
            this.exitMessage = line;
            this.out.println(line);
         }

         br.close();
      } catch (IOException var3) {
         var3.printStackTrace();
      }
   }
}
