package com.adventnet.tools.prevalent;

import java.io.File;
import java.io.FileNotFoundException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.StringTokenizer;

public final class Vendee {
   private static Vendee client = null;
   private String fileName = null;
   private String lastAccessedString = null;
   private Date expiryDate = null;
   private String dir = "";
   private String date = null;
   private boolean register = false;
   private String productName = null;
   private String productVersion = null;
   private String userName = null;
   private String userType = null;
   private String companyName = null;
   private String invalidFile = "Invalid License File";
   private boolean mode = true;

   public void setMode(boolean mode) {
      this.mode = mode;
   }

   private Vendee() {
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

   public static Vendee getInstance() {
      if (client == null) {
         client = new Vendee();
      }

      return client;
   }

   boolean first(String user, String company, String trialKey, String evalDays, String prdExpiryDate, String check, String fKey) {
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
            Date uploadDate = LUtil.getTheDate(uploadString, false);
            Date installationExpiryDate = LUtil.getTheDate(installationExpiryString, false);
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = util.getFirstTimeUser();
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String regCheck = util.getTheRegCheck();
            String fileKey = util.getFileKey();
            userName = user;
            companyName = company;
            key = trialKey;
            regCheck = check;
            fileKey = fKey;

            try {
               Date evalExpiryDate = new Date(0L);
               hostName = util.getLocalHostName();
               Calendar cal = Calendar.getInstance();
               Date lastAccessedDate = LUtil.getCurrentDate(cal);
               if (this.compareTo(lastAccessedDate, uploadDate) < 0) {
                  this.showError("ERROR CODE : 516", this.invalidFile, 516);
                  return false;
               } else if (regCheck.equals("T") && this.compareTo(installationExpiryDate, lastAccessedDate) <= 0) {
                  this.showError("ERROR CODE : 517", this.invalidFile, 517);
                  return false;
               } else {
                  if (!regCheck.equals("F")) {
                     Calendar expCal = new GregorianCalendar();
                     if (evalDays != null) {
                        noOfEvalDays = Integer.parseInt(evalDays);
                        expCal.add(5, noOfEvalDays);
                     } else {
                        ArrayList kDate = new ArrayList();
                        StringTokenizer stoken = new StringTokenizer(prdExpiryDate, "-");

                        while (stoken.hasMoreTokens()) {
                           kDate.add(stoken.nextElement());
                        }

                        int y = new Integer((String)kDate.get(0));
                        int m = new Integer((String)kDate.get(1));
                        int d = new Integer((String)kDate.get(2));
                        expCal.set(y, m - 1, d);
                     }

                     if (configTrialUser) {
                        evalExpiryDate = LUtil.getCurrentDate(expCal);
                     } else {
                        Date test = LUtil.getCurrentDate(expCal);
                        if (this.compareTo(test, installationExpiryDate) < 0) {
                           evalExpiryDate = test;
                        } else {
                           evalExpiryDate = installationExpiryDate;
                        }
                     }

                     if (this.compareTo(evalExpiryDate, lastAccessedDate) <= 0) {
                        this.showError("ERROR CODE : 512", "Invalid License File", 512);
                        return false;
                     }

                     if (evalDays == null) {
                        long second = evalExpiryDate.getTime();
                        long first = lastAccessedDate.getTime();
                        long diff = (second - first) / 86400000L;
                        noOfEvalDays = (int)diff;
                     }
                  }

                  String evalExpiryString = this.getTheString(evalExpiryDate);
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
                     regCheck,
                     null,
                     fileKey
                  );
                  util.serialize();
                  this.expiryDate = evalExpiryDate;
                  return true;
               }
            } catch (FileNotFoundException var36) {
               this.showError("ERROR CODE : 1001", "File access denied, Check the user previllages , For more details", 1001);
               return false;
            } catch (Exception var37) {
               this.showError("ERROR CODE : 469", this.invalidFile, 469);
               return false;
            }
         } else {
            return false;
         }
      } catch (Exception var38) {
         this.showError("ERROR CODE : 513", this.invalidFile, 513);
         return false;
      }
   }

   private File getTheFile(String fileNameArg) {
      File lFile = new File(fileNameArg);
      if (!lFile.exists()) {
         lFile = new File(LUtil.getDir() + File.separatorChar + fileNameArg);
         if (lFile.exists()) {
            return lFile;
         }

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

      return lFile;
   }

   boolean getRegisterState(String user, String company, String regKey, String fileKey) {
      try {
         File serFile = this.getTheFile(this.fileName);
         if (!serFile.exists()) {
            this.showError("ERROR CODE : 518", this.invalidFile, 518);
            return false;
         } else {
            Indication util = Indication.getInstance();
            util.deSerialize();
            int map = util.getProductName();
            String minorVersion = util.getProductVersion();
            float licenseVersion = util.getLicenseVersion();
            int noOfEvalDays = util.getNoOfEvalDays();
            String installationExpiryString = util.getInstallationExpiryDate();
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = util.getFirstTimeUser();
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String evalExpiryString = util.getEvalExpiryDate();
            String lastAccessedString = util.getLastAccessedDate();
            String regCheck = util.getTheRegCheck();
            evalExpiryString = "never";
            isFirstTimeUser = true;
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
               regCheck,
               null,
               fileKey
            );
            util.serialize();
            return true;
         }
      } catch (Exception var21) {
         this.showError("ERROR CODE : 515", this.invalidFile, 515);
         return false;
      }
   }

   public String getTheLastAccessedDate() {
      return this.lastAccessedString;
   }

   public Date getEvaluationExpiryDate() {
      return this.expiryDate;
   }

   int compareTo(Date date1, Date date2) {
      long thisTime = date1.getTime();
      long anotherTime = date2.getTime();
      return thisTime < anotherTime ? -1 : (thisTime == anotherTime ? 0 : 1);
   }

   String getTheString(Date dd) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(dd);
      String year = new Integer(cal.get(1)).toString();
      String month = new Integer(cal.get(2)).toString();
      String day = new Integer(cal.get(5)).toString();
      return year + " " + month + " " + day;
   }

   void setDir(String dirArg) {
      if (dirArg != null) {
         this.dir = dirArg;
      }
   }

   String getDir() {
      return this.dir;
   }

   private void setProductName(String name) {
      this.productName = name;
   }

   private void setProductVersion(String name) {
      this.productVersion = name;
   }

   private void setUserName(String name) {
      this.userName = name;
   }

   private void setUserType(String name) {
      this.userType = name;
   }

   private void setCompanyName(String name) {
      this.companyName = name;
   }

   String getProductName() {
      return this.productName;
   }

   String getProductVersion() {
      return this.productVersion;
   }

   String getUserName() {
      return this.userName;
   }

   String getUserType() {
      return this.userType;
   }

   String getCompanyName() {
      return this.companyName;
   }

   public boolean readFile() {
      Indication util = null;

      try {
         util = Indication.getInstance();
         util.deSerialize();
         util.productNameDeSerialize();
      } catch (Exception var21) {
         this.showError("ERROR CODE : 520", this.invalidFile, 520);
         return false;
      }

      int map = util.getProductName();
      String product = new Integer(map).toString();
      int prod = util.getProductNameInt();
      if (map != prod) {
         this.showError("ERROR CODE : 521", this.invalidFile, 521);
         return false;
      } else {
         this.setProductName(Laterality.productName[map]);
         String version = util.getProductVersion();
         this.setProductVersion(version);
         String userName = util.getTheUserName();
         this.setUserName(userName);
         String companyName = util.getTheCompanyName();
         this.setCompanyName(companyName);
         String key = util.getTheKey();
         String hostName = util.getTheHostName();
         String lastAccessedString = util.getLastAccessedDate();
         String regCheck = util.getTheRegCheck();
         this.setUserType(regCheck);

         try {
            try {
               ArrayList s = this.getTrial(product, version, userName, companyName, key, regCheck);
               if (s.contains(key)) {
                  String regProduct = new Integer(map).toString();
                  ROperation operation = ROperation.getInstance();
                  String regisKey = operation.getRegValues(regProduct, version);
                  int index = regisKey.lastIndexOf("-");
                  if (index != -1) {
                     String registryKey = regisKey.substring(0, index);
                  }

                  String dateKey = "";
                  if (regCheck.equals("T")) {
                     dateKey = "-" + lastAccessedString.replace(' ', ':');
                     boolean registryboolean = false;
                     registryboolean = operation.writeRegValue(regProduct, version, key + dateKey);
                  }

                  if (key.length() == 24) {
                     Formalize.getInstance().setType(key);
                  }

                  return true;
               }

               if (key.length() == 20) {
                  try {
                     NRearward nRear = new NRearward(userName, key, map);
                     nRear.getRegistered();
                     String[] props = nRear.getPropValues();
                     int lType = Integer.parseInt(props[3]);
                     Formalize.getInstance().setOldType(lType);
                     return nRear.isValidationOk();
                  } catch (Exception var20) {
                     this.showError("ERROR CODE : 522", this.invalidFile, 522);
                     return false;
                  }
               }

               return false;
            } catch (Exception var22) {
               var22.printStackTrace();
            }
         } catch (Exception var23) {
         }

         return false;
      }
   }

   public ArrayList getTrial(String product, String version, String user, String company, String key, String userType) throws Exception {
      Modulation k = Modulation.getInstance();
      ArrayList list = new ArrayList();
      WebGet wget = WebGet.getInstance();
      String str = wget.getValues(key, "WEB");
      StringTokenizer st = new StringTokenizer(str, ",");
      String type = null;
      String d = null;

      String a;
      for (a = null; st.hasMoreTokens(); a = st.nextToken()) {
         d = st.nextToken();
      }

      if (a != null && a.length() == 3) {
         type = a.substring(1, 2);
      }

      if (userType.equals("T")) {
         if (d.length() == 3) {
            StringBuffer strBuff = new StringBuffer();
            strBuff.append(new Integer(k.getInt(d.charAt(0))).toString());
            strBuff.append(" ");
            strBuff.append(new Integer(k.getInt(d.charAt(1))).toString());
            strBuff.append(" ");
            strBuff.append(new Integer(k.getInt(d.charAt(2))).toString());
            this.date = strBuff.toString();
         }

         list.add(k.getKey(user, company, product, type, version, this.date, userType, "@@"));
      } else if (userType.equals("R") && key.length() == 24) {
         String macAdd = this.getTheMacID();
         if (!macAdd.equals("NULL") || !macAdd.equals("null")) {
            MacComp comp = MacComp.getInstance();
            String mac = MacComp.processString(comp.getTheStringForProcess(comp.getTheFinalValue(macAdd)));
            list.add(k.getKey(user, company, product, type, version, mac));
         }

         String[] macArray = new String[]{"db", "14", "e9", "41", "aa", "6b", "6c", "3c", "cd", "e3"};

         for (int i = 0; i < macArray.length; i++) {
            list.add(k.getKey(user, company, product, type, version, macArray[i]));
         }
      }

      return list;
   }

   public String getTheMacID() {
      Intonation intonate = Intonation.getInstance();
      return intonate.getTheMAC("NO");
   }

   public String getTheMacID(String MacId) {
      Intonation intonate = Intonation.getInstance();
      return intonate.getTheMAC(MacId);
   }

   public boolean getClienteleState() {
      try {
         File serFile = this.getTheFile(this.fileName);
         if (!serFile.exists()) {
            this.showError("ERROR CODE : 525", this.invalidFile, 525);
            return false;
         } else {
            Indication util = Indication.getInstance();
            util.deSerialize();
            int map = util.getProductName();
            String minorVersion = util.getProductVersion();
            float licenseVersion = util.getLicenseVersion();
            int noOfEvalDays = util.getNoOfEvalDays();
            String installationExpiryString = util.getInstallationExpiryDate();
            Date installationExpiryDate = LUtil.getTheDate(installationExpiryString, false);
            boolean configTrialUser = util.getConfigTrialUser();
            boolean isFirstTimeUser = util.getFirstTimeUser();
            String userName = util.getTheUserName();
            String companyName = util.getTheCompanyName();
            String key = util.getTheKey();
            String hostName = util.getTheHostName();
            String regCheck = util.getTheRegCheck();
            String fileKey = util.getFileKey();
            if (util.getLastAccessedDate().toString().equals(" ")) {
               return false;
            } else {
               Calendar cal = Calendar.getInstance();
               Date currentDate = LUtil.getCurrentDate(cal);
               String currentString = this.getTheString(currentDate);
               String evalExpiryString = util.getEvalExpiryDate();
               Date evalExpiryDate = LUtil.getTheDate(evalExpiryString, false);
               this.lastAccessedString = util.getLastAccessedDate();
               Date lastAccessedDate = LUtil.getTheDate(this.lastAccessedString, false);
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
                     regCheck,
                     null,
                     fileKey
                  );
                  util.serialize();
                  this.expiryDate = evalExpiryDate;
                  return true;
               } else if (this.compareTo(lastAccessedDate, currentDate) > 0) {
                  this.showError("ERROR CODE : 527", "Inconsistent change detected in date settings.\n Please restore original date settings.", 527);
                  this.expiryDate = evalExpiryDate;
                  return false;
               } else {
                  String regProduct = new Integer(map).toString();
                  String mess = null;
                  if (regCheck.equals("T")) {
                     mess = "Trial period has expired";
                  } else {
                     mess = "Registered period has expired";
                  }

                  this.showError("ERROR CODE : 519", mess, 519);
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
                     regCheck,
                     null,
                     fileKey
                  );
                  util.serialize();
                  if (userName.equals("Evaluation User")) {
                     String evalFile = LUtil.getDir() + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml";
                     File f = new File(evalFile);
                     f.delete();
                     File tEditionDir = new File(LUtil.getDir() + File.separator + "editionchange");
                     if (tEditionDir.exists() && tEditionDir.isDirectory()) {
                        LUtil.deleteFilesInDir(tEditionDir);
                     }
                  }

                  String lastDate = "-" + currentString.replace(' ', ':');
                  String product = new Integer(map).toString();
                  ROperation operation = ROperation.getInstance();
                  operation.writeRegValue(regProduct, minorVersion, key + lastDate);
                  this.register = true;
                  return false;
               }
            }
         }
      } catch (FileNotFoundException var29) {
         this.showError("ERROR CODE : 1002", "File access denied, Check the user previllages , For more details", 1002);
         return false;
      } catch (Exception var30) {
         this.showError("ERROR CODE : 523", this.invalidFile, 523);
         return false;
      }
   }

   public boolean getRegister() {
      return this.register;
   }

   private void showError(String code, String invalidFile, int codeInt) {
      String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
      if (this.mode) {
         try {
            LUtil.showError(code, invalidFile, contactMesg, "Error", codeInt);
         } catch (Error var6) {
            LUtil.showCMDError(code, invalidFile, contactMesg, codeInt);
         }
      } else {
         LUtil.showCMDError(code, invalidFile, contactMesg, codeInt);
      }
   }
}
