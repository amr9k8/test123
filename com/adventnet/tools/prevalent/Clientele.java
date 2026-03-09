package com.adventnet.tools.prevalent;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.StringTokenizer;

public final class Clientele {
   String fileName = null;
   private String dir = "";
   private String contactMesg = "\n\n"
      + ToolsUtils.getString(
         "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com"
      )
      + "\n\n";
   private String dateChangeMesg = ToolsUtils.getString("Inconsistent product configuration.\n Please restore original settings.");
   private String invalidLicenseMesg = ToolsUtils.getString("Invalid License");
   private String trialExpiryMesg = ToolsUtils.getString("Trial Period has expired");
   private String productExpiryMesg = ToolsUtils.getString("Product trial version expired");
   private String invalidKey = ToolsUtils.getString("Invalid key");
   private Date expiryDate;
   private boolean register = false;
   private static String userNameForLauncher;
   private static Clientele client = null;
   private String lastAccessedString;

   private Clientele() {
      StringBuffer strBuff = new StringBuffer();
      strBuff.append("p");
      strBuff.append("e");
      strBuff.append("ti");
      strBuff.append("n");
      strBuff.append("f");
      strBuff.append("o.d");
      strBuff.append("a");
      strBuff.append("t");
      this.fileName = strBuff.toString();
   }

   public static Clientele getInstance() {
      if (client == null) {
         client = new Clientele();
      }

      return client;
   }

   public static Date getCurrentDate(Calendar cal) {
      long timeInMillis = cal.getTime().getTime();
      long hours = cal.get(11);
      long minutes = cal.get(12);
      long seconds = cal.get(13);
      long milliseconds = cal.get(14);
      Calendar cal2 = Calendar.getInstance();
      int year = cal.get(1);
      int date = cal.get(5);
      int month = cal.get(2);
      cal2.set(year, month, date);
      long todayTimeInMillis = hours * 60L * 60L * 1000L + minutes * 60L * 1000L + seconds * 1000L + milliseconds;
      long todayStartTimeInMillis = timeInMillis - todayTimeInMillis;
      return new Date(todayStartTimeInMillis);
   }

   public int compareTo(Date date1, Date date2) {
      long thisTime = date1.getTime();
      long anotherTime = date2.getTime();
      return thisTime < anotherTime ? -1 : (thisTime == anotherTime ? 0 : 1);
   }

   public boolean getClienteleState() {
      try {
         File serFile = this.getTheFile(this.fileName);
         if (serFile.exists()) {
            Indication util = Indication.getInstance();
            util.deSerialize();
            int map = util.getProductName();
            String minorVersion = util.getProductVersion();
            float licenseVersion = util.getLicenseVersion();
            int noOfEvalDays = util.getNoOfEvalDays();
            String installationExpiryString = util.getInstallationExpiryDate();
            Date installationExpiryDate = this.getTheDate(installationExpiryString, false);
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = util.getFirstTimeUser();
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String regCheck = util.getTheRegCheck();
            if (!util.getLastAccessedDate().toString().equals(" ")) {
               Calendar cal = Calendar.getInstance();
               Date currentDate = getCurrentDate(cal);
               String currentString = this.getTheString(currentDate);
               String evalExpiryString = util.getEvalExpiryDate();
               Date evalExpiryDate = this.getTheDate(evalExpiryString, false);
               this.lastAccessedString = util.getLastAccessedDate();
               Date lastAccessedDate = this.getTheDate(this.lastAccessedString, false);
               isFirstTimeUser = true;
               if (this.compareTo(lastAccessedDate, currentDate) <= 0 && this.compareTo(evalExpiryDate, currentDate) > 0) {
                  util.addEntry(
                     map,
                     minorVersion,
                     currentString,
                     evalExpiryString,
                     installationExpiryString,
                     noOfEvalDays,
                     configTrialUser,
                     licenseVersion,
                     isFirstTimeUser,
                     key,
                     userName,
                     companyName,
                     hostName,
                     regCheck
                  );
                  util.serialize();
                  this.expiryDate = evalExpiryDate;
                  return true;
               }

               if (this.compareTo(lastAccessedDate, currentDate) > 0) {
                  LUtil.showError("ERROR CODE : 102", this.dateChangeMesg, this.contactMesg, "Error", 102);
                  this.expiryDate = evalExpiryDate;
                  return false;
               }

               LUtil.showError("", this.trialExpiryMesg, this.contactMesg, "Error", -1);
               util.addEntry(
                  map,
                  minorVersion,
                  currentString,
                  evalExpiryString,
                  installationExpiryString,
                  noOfEvalDays,
                  configTrialUser,
                  licenseVersion,
                  isFirstTimeUser,
                  key,
                  userName,
                  companyName,
                  hostName,
                  regCheck
               );
               util.serialize();
               String lastDate = "-" + currentString.replace(' ', ':');
               String product = new Integer(map).toString();
               ROperation operation = ROperation.getInstance();
               operation.writeRegValue(product, minorVersion, key + lastDate);
               this.register = true;
               return false;
            }
         }

         return true;
      } catch (Exception var26) {
         LUtil.showError("ERROR CODE : 202", this.invalidLicenseMesg, this.contactMesg, "Error", 202);
         return false;
      }
   }

   public static boolean getIsFirstTimeUser() {
      try {
         Indication util = Indication.getInstance();
         util.deSerialize();
         return util.getFirstTimeUser();
      } catch (Exception var1) {
         return false;
      }
   }

   public String getTheUserNameForLauncher() {
      return userNameForLauncher;
   }

   public static String getTheRegisterCheck() {
      try {
         Indication util = Indication.getInstance();
         util.deSerialize();
         userNameForLauncher = util.getTheUserName();
         return util.getTheRegCheck();
      } catch (Exception var1) {
         return "exception";
      }
   }

   public Date getTheDate(String date, boolean boo) {
      Calendar cal = Calendar.getInstance();
      if (date.equals(" ")) {
         return cal.getTime();
      } else {
         StringTokenizer st = null;
         if (boo) {
            st = new StringTokenizer(date, ":");
         } else {
            st = new StringTokenizer(date, " ");
         }

         if (st.countTokens() != 3) {
            return cal.getTime();
         } else {
            ArrayList array = new ArrayList();

            while (st.hasMoreTokens()) {
               array.add(st.nextToken());
            }

            cal.set(new Integer((String)array.get(0)), new Integer((String)array.get(1)), new Integer((String)array.get(2)));
            return getCurrentDate(cal);
         }
      }
   }

   public String getTheString(Date dd) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(dd);
      String year = new Integer(cal.get(1)).toString();
      String month = new Integer(cal.get(2)).toString();
      String day = new Integer(cal.get(5)).toString();
      return year + " " + month + " " + day;
   }

   public boolean first(String keyDate, String user, String company, String trialKey) {
      try {
         File serFile = this.getTheFile(this.fileName);
         if (serFile.exists()) {
            Indication util = Indication.getInstance();
            util.deSerialize();
            int map = util.getProductName();
            String minorVersion = util.getProductVersion();
            float licenseVersion = util.getLicenseVersion();
            int noOfEvalDays = util.getNoOfEvalDays();
            String installationExpiryString = util.getInstallationExpiryDate();
            String uploadString = util.getLastAccessedDate();
            Date uploadDate = this.getTheDate(uploadString, false);
            Date installationExpiryDate = this.getTheDate(installationExpiryString, false);
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = util.getFirstTimeUser();
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String regCheck = util.getTheRegCheck();
            userName = user;
            companyName = company;
            key = trialKey;

            try {
               new Date(0L);
               hostName = util.getLocalHostName();
               Calendar cal = Calendar.getInstance();
               Date lastAccessedDate = getCurrentDate(cal);
               if (this.compareTo(lastAccessedDate, uploadDate) < 0) {
                  LUtil.showError("ERROR CODE : 101", this.dateChangeMesg, this.contactMesg, "Error", 101);
                  return false;
               } else if (this.compareTo(installationExpiryDate, lastAccessedDate) <= 0) {
                  LUtil.showError("", this.productExpiryMesg, this.contactMesg, "Information", -2);
                  return false;
               } else {
                  Calendar expCal = Calendar.getInstance();
                  ArrayList kDate = new ArrayList();
                  StringTokenizer stoken = new StringTokenizer(keyDate, " ");

                  while (stoken.hasMoreTokens()) {
                     kDate.add(stoken.nextElement());
                  }

                  int d = new Integer((String)kDate.get(0));
                  int m = new Integer((String)kDate.get(1)) - 1;
                  int y = new Integer((String)kDate.get(2)) + 2000;
                  expCal.set(y, m, d);
                  Date e;
                  if (configTrialUser) {
                     e = getCurrentDate(expCal);
                  } else {
                     Date test = getCurrentDate(expCal);
                     if (this.compareTo(test, installationExpiryDate) < 0) {
                        e = test;
                     } else {
                        e = installationExpiryDate;
                     }
                  }

                  if (this.compareTo(e, lastAccessedDate) <= 0) {
                     LUtil.showError("ERROR CODE : 507", this.invalidKey, this.contactMesg, "Error", 507);
                     return false;
                  } else {
                     long second = e.getTime();
                     long first = lastAccessedDate.getTime();
                     long diff = (second - first) / 86400000L;
                     noOfEvalDays = (int)diff;
                     String evalExpiryString = this.getTheString(e);
                     this.lastAccessedString = this.getTheString(lastAccessedDate);
                     isFirstTimeUser = true;
                     util.addEntry(
                        map,
                        minorVersion,
                        this.lastAccessedString,
                        evalExpiryString,
                        installationExpiryString,
                        noOfEvalDays,
                        configTrialUser,
                        licenseVersion,
                        isFirstTimeUser,
                        key,
                        userName,
                        companyName,
                        hostName,
                        regCheck
                     );
                     util.serialize();
                     this.expiryDate = e;
                     return true;
                  }
               }
            } catch (Exception var39) {
               return false;
            }
         } else {
            return false;
         }
      } catch (Exception var40) {
         LUtil.showError("ERROR CODE : 203", this.invalidLicenseMesg, this.contactMesg, "Error", 203);
         return false;
      }
   }

   public String getTheLastAccessedDate() {
      return this.lastAccessedString;
   }

   public Date getEvaluationExpiryDate() {
      return this.expiryDate;
   }

   public boolean getRegister() {
      return this.register;
   }

   public boolean getRegisterState(String user, String company, String regKey) {
      try {
         File serFile = this.getTheFile(this.fileName);
         if (serFile.exists()) {
            Indication util = Indication.getInstance();
            util.deSerialize();
            int map = util.getProductName();
            String minorVersion = util.getProductVersion();
            float licenseVersion = util.getLicenseVersion();
            int noOfEvalDays = util.getNoOfEvalDays();
            String installationExpiryString = util.getInstallationExpiryDate();
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = true;
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String evalExpiryString = util.getEvalExpiryDate();
            String lastAccessedString = util.getLastAccessedDate();
            String regCheck = util.getTheRegCheck();
            evalExpiryString = "never";
            if (hostName.equals(" ")) {
               hostName = util.getLocalHostName();
            }

            regCheck = "R";
            util.addEntry(
               map,
               minorVersion,
               lastAccessedString,
               evalExpiryString,
               installationExpiryString,
               noOfEvalDays,
               configTrialUser,
               licenseVersion,
               isFirstTimeUser,
               regKey,
               user,
               company,
               hostName,
               regCheck
            );
            util.serialize();
         }

         return true;
      } catch (Exception var20) {
         LUtil.showError("ERROR CODE : 205", this.invalidLicenseMesg, this.contactMesg, "Error", 205);
         return false;
      }
   }

   private File getTheFile(String fileNameArg) {
      File lFile = new File(fileNameArg);
      if (!lFile.exists()) {
         lFile = new File(this.dir + File.separatorChar + fileNameArg);
         if (!lFile.exists()) {
            lFile = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + fileNameArg);
            if (lFile.exists()) {
               return lFile;
            }

            URL fileUrl = this.getClass().getResource("/" + fileNameArg);

            try {
               String fName = LUtil.getFileName(fileUrl);
               lFile = new File(fName);
            } catch (Exception var5) {
            }
         }
      }

      return lFile;
   }

   void setDir(String dirArg) {
      if (dirArg != null) {
         this.dir = dirArg;
      }
   }

   String getDir() {
      return this.dir;
   }

   boolean checkExpiry() {
      try {
         Indication util = Indication.getInstance();
         util.deSerialize();
         String expDate = util.getRegExpiryDate();
         if (expDate != null && !expDate.equals("") && !expDate.equals("NULL")) {
            Date expiryDate = this.getTheDate(expDate, false);
            Calendar cal = Calendar.getInstance();
            Date currentDate = getCurrentDate(cal);
            int comp = this.compareTo(expiryDate, currentDate);
            return comp >= 0;
         } else {
            return true;
         }
      } catch (Exception var7) {
         return false;
      }
   }
}
