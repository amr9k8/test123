package com.manageengine.adssp.server.db.dbinitializer;

import com.adventnet.db.adapter.postgres.DefaultPostgresDBInitializer;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.ServerFailureException;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSPPostgresDBInitializer extends DefaultPostgresDBInitializer {
   Logger logger = Logger.getLogger(ADSSPPostgresDBInitializer.class.getName());

   public boolean startDBServer(int port, String host, String userName, String password) throws IOException {
      try {
         return super.startDBServer(port, host, userName, password);
      } catch (ServerFailureException var7) {
         var7.printStackTrace();
         Boolean isInvokedFromScript = Boolean.getBoolean("startscript");
         if (var7.getErrorCode() == 10018) {
            if (isInvokedFromScript) {
               ConsoleOut.println("Trying to grant permission for postgres data and ext_conf directory.");
            }

            this.logger.log(Level.INFO, "Trying to grant permission for postgres data and ext_conf directory.");
            if (this.grantPermissionForDataDirectory()) {
               if (isInvokedFromScript) {
                  ConsoleOut.println("Trying to start database.");
               }

               return super.startDBServer(port, host, userName, password);
            }
         }

         throw var7;
      }
   }

   private boolean grantPermissionForDataDirectory() {
      Map<String, String> env = System.getenv();
      String machineName = env.get("COMPUTERNAME");
      String domain = env.get("USERDOMAIN");
      String appUserName = env.get("USERNAME");
      if (!appUserName.equalsIgnoreCase(machineName + "$")) {
         try {
            String initPgsql = this.getFilePath("initPgsql.bat");
            int exitCode = this.executeCommandAsAdmin(initPgsql, " ", "waitFor");
            if (exitCode == 0 && checkDirectoryPermissions(this.dataDirectory, appUserName, domain)) {
               this.logger.log(Level.SEVERE, "Permission successfully set for data directory");
               return true;
            }

            this.logger.log(Level.SEVERE, "Error in setting permissions for data and ext_conf directory");
         } catch (Exception var7) {
            this.logger.log(Level.SEVERE, "Exception while checking data directory permissions", (Throwable)var7);
         }
      }

      return false;
   }

   protected void validateVersion() throws IOException {
      try {
         String version = this.getVersion();
         String[] versionIndex = version.split("\\.");
         String shortVersion = versionIndex[0] + "." + versionIndex[1];
         Float dbVer = new Float(shortVersion);
         if (dbVer < new Float("9.2")) {
            throw new UnsupportedOperationException(
               "Trying to connect to an incompatible version, PostgreSQL " + version + ". Only PostgreSQL versions 9.2 and above are supported"
            );
         }
      } catch (Exception var5) {
         throw new IOException(var5.getMessage(), var5);
      }
   }

   private static boolean checkDirectoryPermissions(String dataDirectory, String userName, String domainName) {
      try {
         List<String> result = ProcessUtil.executeAndGetOutput(false, Paths.get(System.getenv("SystemRoot"), "system32", "icacls").toString(), dataDirectory);
         if (result != null && !result.isEmpty()) {
            String preWinLogonName = (domainName + "\\" + userName).toUpperCase();

            for (String line : result) {
               if (line.trim().toUpperCase().contains(preWinLogonName) && line.contains("(F)")) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return false;
   }

   private int executeCommandAsAdmin(String... arguments) {
      Process process = null;

      byte processBuilder;
      try {
         List<String> command = new ArrayList<>();
         command.add(this.getFilePath("RunAsAdmin.exe"));
         command.addAll(Arrays.asList(arguments));
         ProcessBuilder processBuilderx = new ProcessBuilder(command);
         process = processBuilderx.start();
         process.waitFor();
         return process.exitValue();
      } catch (Exception var9) {
         this.logger.log(Level.INFO, "Exception in executeCommandAsAdmin", (Throwable)var9);
         processBuilder = -1;
      } finally {
         if (process != null) {
            process.destroy();
         }
      }

      return processBuilder;
   }

   private String getFilePath(String fileName) {
      String filePath = Paths.get(System.getProperty("server.home"), "bin", fileName).toAbsolutePath().toString();

      try {
         String tmpDir = System.getProperty("CUSTOM_TMP_PATH");
         if (tmpDir != null && !tmpDir.isEmpty()) {
            Path tmpFilePath = Paths.get(tmpDir, "bin", fileName);
            if (tmpFilePath.toFile().exists()) {
               filePath = tmpFilePath.toAbsolutePath().toString();
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return filePath;
   }
}
