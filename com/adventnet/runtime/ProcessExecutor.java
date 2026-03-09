package com.adventnet.runtime;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

@Deprecated
public class ProcessExecutor {
   private static final Logger LOGGER = Logger.getLogger(ProcessExecutor.class.getName());
   private static final String CMD_TIMEOUT = "/usr/bin/timeout";
   private static final int STATUS_ERROR = -1;

   private ProcessExecutor() {
   }

   private static String[] concatString(String[] first, String[] second) {
      String[] both = new String[first.length + second.length];

      for (int i = 0; i < first.length; i++) {
         both[i] = first[i];
      }

      for (int j = first.length; j < both.length; j++) {
         both[j] = second[j - first.length];
      }

      return both;
   }

   public static Process execute(String[] command, int timeout) throws IOException {
      String[] commandToExecute = command;
      String msg = "";
      Process process = null;

      try {
         if (timeout > 0) {
            String[] timeoutCommand = new String[]{"/usr/bin/timeout", Integer.toString(timeout)};
            commandToExecute = concatString(timeoutCommand, command);
         }

         msg = Arrays.toString((Object[])command) + ", Timeout: " + timeout + " seconds";
         LOGGER.info("Exec called with Command: " + msg);
         ProcessBuilder processBuilder = new ProcessBuilder(commandToExecute);
         return processBuilder.start();
      } catch (IOException var6) {
         LOGGER.log(Level.INFO, "Exception while executing command " + msg, (Throwable)var6);
         throw var6;
      }
   }

   public static Process execute(String command, int timeout) throws IOException {
      String[] cmd = new String[]{command};
      return execute(cmd, timeout);
   }

   private static void closeStream(Closeable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (IOException var2) {
            LOGGER.log(Level.SEVERE, "Exception occurred while closing stream ", (Throwable)var2);
         }
      }
   }

   private static String readContentFromStream(InputStream ipStream) {
      StringBuilder content = new StringBuilder();
      String line = "";
      BufferedReader bufferedReader = null;

      try {
         bufferedReader = new BufferedReader(new InputStreamReader(ipStream));

         while ((line = bufferedReader.readLine()) != null) {
            content.append(line);
            content.append("\n");
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception occurred while reading content from Input Stream. ", (Throwable)var8);
      } finally {
         closeStream(bufferedReader);
      }

      return content.toString();
   }

   public static int exec(String[] command, int timeout) {
      int exitStatus = -1;
      InputStream errorStream = null;
      InputStream outputStream = null;

      try {
         Process process = execute(command, timeout);
         if (process != null) {
            errorStream = process.getErrorStream();
            String error = readContentFromStream(errorStream);
            LOGGER.info("Error : " + error);
            outputStream = process.getInputStream();
            String output = readContentFromStream(outputStream);
            LOGGER.info("Output : " + output);
            exitStatus = process.waitFor();
         }
      } catch (Exception var11) {
         LOGGER.log(Level.INFO, "Exception while executing command ", (Throwable)var11);
      } finally {
         LOGGER.info("Command Exited with status : " + exitStatus);
         closeStream(errorStream);
         closeStream(outputStream);
      }

      return exitStatus;
   }

   public static int exec(String command, int timeout) {
      String[] cmd = new String[]{command};
      return exec(cmd, timeout);
   }
}
