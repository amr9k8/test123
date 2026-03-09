package com.manageengine.adssp.server.common;

import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.tools.prevalent.ConsoleOut;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBUserPasswordHandler {
   private static Logger logger = Logger.getLogger(DBUserPasswordHandler.class.getName());

   public static void main(String[] args) {
      try {
         String changeDBPasswordBat = System.getProperty("server.home") + File.separator + "bin" + File.separator + "changeDBPassword.bat";
         String newPassword = PersistenceUtil.generateRandomPassword();
         ProcessBuilder processBuilder = new ProcessBuilder(changeDBPasswordBat, "-U", "postgres", "-p", "Stonebraker", "-P", newPassword);
         processBuilder.redirectErrorStream(true);
         Process process = processBuilder.start();

         try (BufferedReader ipBuf = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line = null;

            while ((line = ipBuf.readLine()) != null) {
               ConsoleOut.println(line);
            }
         }

         if (process.waitFor() == 0) {
            ConsoleOut.println("Super User Password Changed");
            changeSuperUserPWDinFile(newPassword);
         } else {
            ConsoleOut.println("Super User Password Not Changed");
         }
      } catch (Exception var18) {
         ConsoleOut.println("Exception occurred while changing the password: " + var18.getMessage());
         logger.log(Level.SEVERE, "::Exception in the DBUserPasswordHandler::" + var18.getMessage());
         System.exit(1);
      }
   }

   private static void changeSuperUserPWDinFile(String newPassword) {
      String dbParamsFilePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf";
      StringBuilder fileString = new StringBuilder();

      try (
         FileReader fileReader = new FileReader(dbParamsFilePath);
         BufferedReader bufferedReader = new BufferedReader(fileReader);
      ) {
         for (String line = bufferedReader.readLine(); line != null; line = bufferedReader.readLine()) {
            if (line.trim().equalsIgnoreCase("superuser_pass=Stonebraker")) {
               line = "superuser_pass=" + newPassword;
            }

            fileString.append(line).append("\n");
         }
      } catch (Exception var63) {
         ConsoleOut.println("Exception in reading DB params file: " + var63);
      }

      try (FileWriter fileWriter = new FileWriter(dbParamsFilePath)) {
         fileWriter.write(fileString.toString());
      } catch (Exception var58) {
         ConsoleOut.println("Exception in writing DB params file: " + var58);
      }
   }
}
