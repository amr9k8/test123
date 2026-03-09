package com.adventnet.db.adapter;

import com.adventnet.mfw.ConsoleOut;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProgressBar extends Thread {
   private static final Logger LOGGER = Logger.getLogger(ProgressBar.class.getName());
   private volatile boolean isRunning = false;
   private int completed = 0;
   private int progressBarLength;
   private Thread thread;
   private long waitTime;
   private ProgressBar.PROGRESS_BAR_TYPE progressBarType;
   private String prefixMessage = "";
   private boolean inConsole = true;

   public ProgressBar(long waitTime, ProgressBar.PROGRESS_BAR_TYPE progressBarType, String prefixMessage, boolean inConsole) {
      this.waitTime = waitTime;
      this.progressBarType = progressBarType;
      this.inConsole = inConsole;
      if (prefixMessage != null) {
         this.prefixMessage = prefixMessage;
      }

      if (ProgressBar.PROGRESS_BAR_TYPE.SIMPLE_PERCENTAGE == progressBarType) {
         this.progressBarLength = 10;
      } else if (ProgressBar.PROGRESS_BAR_TYPE.FLOW_BAR == progressBarType) {
         this.progressBarLength = 50;
      }

      this.thread = new Thread(this);
      this.thread.setPriority(1);
   }

   public void startProgressBar() {
      this.isRunning = true;
      this.thread.start();
   }

   public void endProgressBar() throws InterruptedException {
      this.isRunning = false;
      this.thread.join();
      this.completed = 100;
      if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.SIMPLE_PERCENTAGE) {
         this.printForSimplePersentage();
      } else if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.FLOW_BAR) {
         StringBuilder sb = new StringBuilder();
         sb.append("\r[");

         for (int i = 0; i < this.progressBarLength; i++) {
            sb.append('=');
         }

         sb.append("] " + this.completed + " %\t");
         ConsoleOut.println(sb.toString() + "\n");
      } else if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.LOADING_CIRCLE) {
         ConsoleOut.print("\rCompleted ...\t\t\n\n");
      }
   }

   @Override
   public void run() {
      try {
         if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.SIMPLE_PERCENTAGE) {
            this.waitTime = this.waitTime / this.progressBarLength;
            byte increment = (byte)(100 / this.progressBarLength);

            for (int i = 0; i < this.progressBarLength; i++) {
               this.printForSimplePersentage();
               if (this.isRunning) {
                  Thread.sleep(this.waitTime);
               }

               this.completed += increment;
            }
         } else if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.FLOW_BAR) {
            ConsoleOut.println('\n' + this.prefixMessage + '\n');
            this.waitTime = this.waitTime / this.progressBarLength;
            byte increment = (byte)(100 / this.progressBarLength);
            StringBuilder sb = new StringBuilder();

            for (int i = 0; i < this.progressBarLength - 1 && this.isRunning; i++) {
               this.completed += increment;
               sb.setLength(0);
               sb.append("\r[");

               int j;
               for (j = 0; j <= i; j++) {
                  sb.append('=');
               }

               sb.append('>');

               while (j < this.progressBarLength - 1) {
                  sb.append(' ');
                  j++;
               }

               sb.append("| " + this.completed + " % ...");
               ConsoleOut.print(sb.toString());
               Thread.sleep(this.waitTime);
            }
         } else if (this.progressBarType == ProgressBar.PROGRESS_BAR_TYPE.LOADING_CIRCLE) {
            ConsoleOut.print("\n" + this.prefixMessage + "\t");
            char[] progressCharArray = new char[]{'|', '/', '-', '\\'};
            this.progressBarLength = progressCharArray.length;

            for (int i = 0; this.isRunning; i = i == this.progressBarLength - 1 ? 0 : i + 1) {
               ConsoleOut.print("\b" + progressCharArray[i]);
               Thread.sleep(250L);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, var5.getMessage());
      }
   }

   private void printForSimplePersentage() {
      String message = this.prefixMessage + " " + this.completed + " % Completed ...";
      LOGGER.log(Level.INFO, message);
      if (this.inConsole) {
         ConsoleOut.println(message);
      }
   }

   public static enum PROGRESS_BAR_TYPE {
      SIMPLE_PERCENTAGE(1),
      FLOW_BAR(2),
      LOADING_CIRCLE(3);

      private int progressBarType;

      private PROGRESS_BAR_TYPE(int t) {
         this.progressBarType = t;
      }

      public int getValue() {
         return this.progressBarType;
      }

      @Override
      public String toString() {
         return String.valueOf(this.progressBarType);
      }
   }
}
