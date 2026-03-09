package com.manageengine.ads.fw.roboupdate.process;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Properties;
import org.json.JSONObject;

class RoboUpdateProcess {
   public static void main(String[] args) {
      Properties prop = new Properties();
      String homeDir = System.getProperty("user.dir");
      int m = homeDir.lastIndexOf("\\");
      homeDir = homeDir.substring(0, m);
      System.setProperty("server.home", homeDir);
      String folder = homeDir + System.getProperty("backUpDir");

      try {
         Date today = Calendar.getInstance().getTime();
         SimpleDateFormat formatter = new SimpleDateFormat("yyMMdd");
         String datenewformat = formatter.format(today);
         String logFileName = "/logs/roboupdatelog-" + datenewformat + ".txt";
         String logFile = homeDir + logFileName;
         initLog(logFile);
         String patchLocation = homeDir + "/Patch/Roboupdate";
         String tempPPMDir = patchLocation + File.separator + "temp";
         RoboUpdateProcessUtil.printMessage("RoboUpdateProcess : " + args[0] + " : " + args[1] + " : " + System.getProperty("java.version"));
         if ("PREINSTALL".equalsIgnoreCase(args[0])) {
            Class classToInvoke = Class.forName(args[1]);
            ProcessorInterface processor = (ProcessorInterface)classToInvoke.newInstance();
            prop = processor.preInstall(args[2], args[3], args[4]);
         } else if ("POSTINSTALL".equalsIgnoreCase(args[0])) {
            Class classToInvoke = Class.forName(args[1]);
            ProcessorInterface processor = (ProcessorInterface)classToInvoke.newInstance();
            prop = processor.postInstall(args[2], args[3], args[4], Boolean.valueOf(args[5]));
         } else if ("INSTALL".equalsIgnoreCase(args[0])) {
            Class classToInvoke = Class.forName(args[1]);
            ProcessorInterface processor = (ProcessorInterface)classToInvoke.newInstance();
            JSONObject patchDetails = RoboUpdateProcessUtil.getPatchForUpdateFromFile();
            RoboUpdateInfoParser parser = null;
            if (patchDetails != null) {
               String ppmPatch = patchDetails.optString("patchFile", null);
               String fileName = RoboUpdateProcessUtil.getParserFilePath(patchDetails, tempPPMDir);
               RoboUpdateProcessUtil.printMessage("Going to parse the file : " + fileName);
               parser = new RoboUpdateInfoParser(fileName);
            }

            prop = processor.install(patchDetails, parser);
         } else if ("REVERT".equalsIgnoreCase(args[0])) {
            Class classToInvoke = Class.forName(args[1]);
            ProcessorInterface processor = (ProcessorInterface)classToInvoke.newInstance();
            JSONObject patchDetails = RoboUpdateProcessUtil.getPatchForUpdateFromFile();
            RoboUpdateInfoParser parser = null;
            if (patchDetails != null) {
               String ppmPatch = patchDetails.optString("patchFile", null);
               String fileName = RoboUpdateProcessUtil.getParserFilePath(patchDetails, tempPPMDir);
               parser = new RoboUpdateInfoParser(fileName);
            }

            Long status = 64L;

            try {
               status = Long.valueOf(args[2]);
            } catch (Exception var18) {
               RoboUpdateProcessUtil.printMessage("Exception while getting status so default failed status is set : " + var18.getMessage());
            }

            prop = processor.revert(patchDetails, parser, status);
         }

         for (String propKey : prop.stringPropertyNames()) {
            if (RoboUpdateConstants.ROBOUPDATE_KEYS_TO_MASK.contains(propKey)) {
               prop.setProperty(propKey, "*******");
            }
         }

         RoboUpdateProcessUtil.printMessage(prop.toString());
         String result = RoboUpdateProcessUtil.convertPropertiesToString(prop);
         RoboUpdateProcessUtil.printMessage(URLEncoder.encode(result, "UTF-8"));
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      System.exit(0);
   }

   public static void initLog(String logFileNameWithAbsolutePath) {
      try {
         File file = new File(logFileNameWithAbsolutePath);
         String logDir = logFileNameWithAbsolutePath.lastIndexOf("/") > 0
            ? logFileNameWithAbsolutePath.substring(0, logFileNameWithAbsolutePath.lastIndexOf("/"))
            : null;
         if (logDir != null) {
            File dir = new File(logDir);
            dir.mkdirs();
         }

         PrintStream logOut = new PrintStream(new FileOutputStream(file, true), true);
         System.setOut(logOut);
         System.setErr(logOut);
         RoboUpdateProcessUtil.printMessage("\n\n");
         RoboUpdateProcessUtil.printMessage("===========================================================================");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
