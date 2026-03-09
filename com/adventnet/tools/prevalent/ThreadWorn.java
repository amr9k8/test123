package com.adventnet.tools.prevalent;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Properties;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class ThreadWorn {
   private static ThreadWorn threadBare = null;
   private String title = null;
   private String lFilePath = "";
   private boolean GUI = true;
   private CMDClass cmdClass = null;
   private LUIGeneral frame = null;
   private Validation valid = null;

   public static ThreadWorn getInstance() {
      if (threadBare == null) {
         threadBare = new ThreadWorn();
      }

      return threadBare;
   }

   public void reInitialize() {
      if (threadBare != null) {
         threadBare = null;
      }

      this.valid.reInitialize();
   }

   public void initalize(String title, String dir, boolean displayFlag) {
      this.initalize(title, dir, displayFlag, false, null, null);
   }

   public void initalize(String title, String dir, boolean displayFlag, boolean hideAgreement) {
      this.initalize(title, dir, displayFlag, hideAgreement, null, null);
   }

   public void initalize(String title, String dir, boolean displayFlag, boolean hideAgreement, String licFile, String userName) {
      String invalidFile = "Invalid License File";
      String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
      this.GUI = displayFlag;
      if (dir != null) {
         this.lFilePath = dir;
      }

      if (licFile != null && userName != null) {
         LUtil.setISMP(true);
      }

      this.title = title;
      boolean alreadyStarted = false;
      String regCheck = null;
      String evalExpiry = null;
      boolean bSupport = false;
      boolean trialMac = false;
      Date installationExpiryDate = null;
      Date lastAccessedDate = null;

      try {
         Indication util = Indication.getInstance();
         util.deSerialize();
         util.productNameDeSerialize();
         alreadyStarted = util.getFirstTimeUser();
         regCheck = util.getTheRegCheck();
         evalExpiry = util.getEvalExpiryDate();
         bSupport = util.getBackwardSupport();
         trialMac = util.isTrialMacBased();
         LUtil.setBackwardSupport(bSupport);
         LUtil.setTrialMacSupport(trialMac);
         String installationExpiryString = util.getInstallationExpiryDate();
         Calendar cal = Calendar.getInstance();
         lastAccessedDate = LUtil.getCurrentDate(cal);
         installationExpiryDate = LUtil.getTheDate(installationExpiryString, false);
      } catch (Exception var24) {
         if (this.GUI) {
            LUtil.showError("ERROR CODE : 532\n", invalidFile, contactMesg, "Error", 532);
         } else {
            LUtil.showCMDError("ERROR CODE : 532\n", invalidFile, contactMesg, 532);
         }

         return;
      }

      String evalFile = this.lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "StandardEvaluation.xml";
      File standardEvalFile = new File(evalFile);
      if (alreadyStarted) {
         this.valid = Validation.getInstance();
         this.valid.validate(this.lFilePath, this.GUI);
         if (this.valid.isVRTUser()) {
            boolean reg = Boolean.valueOf(System.getProperty("Upgrade"));
            boolean licenseUpgrade = Boolean.valueOf(System.getProperty("licenseUpgrade"));
            if (licenseUpgrade) {
               this.licenseUpgrade();
               return;
            }

            if (reg) {
               this.nonXWindowRegister();
            } else if (regCheck.equals("T")) {
               long days = this.valid.getEvaluationDays();
               if (days != 0L) {
                  System.out.println(ToolsUtils.getString("This evaluation copy is valid for") + " " + days + " " + ToolsUtils.getString("days"));
               } else {
                  String sr = null;
                  sr = this.valid.getUserType();
                  if (!sr.equals("F")) {
                     System.out.println(ToolsUtils.getString("Today is the last day for evaluation"));
                  } else {
                     System.out.println(ToolsUtils.getString("This product is running in Free license mode"));
                  }
               }
            }
         }

         boolean b = false;
         if (System.getProperty("IsWeb") != null) {
            b = Boolean.valueOf(System.getProperty("IsWeb"));
         }

         if (!this.valid.getRegister() || b) {
            return;
         }

         this.showLicenseScreen();
      } else {
         String autoUserName = System.getProperty("tools.licenseUserName");
         String autoLicenseFile = System.getProperty("tools.licenseFileName");
         if (autoUserName != null && autoLicenseFile != null) {
            this.valid = Validation.getInstance();
            boolean success = this.valid.doValidation(this.lFilePath, autoUserName, autoLicenseFile, this.GUI);
            if (success) {
               this.valid.copyLicenseFile(this.lFilePath, autoLicenseFile);
            }

            return;
         }

         if (licFile != null && userName != null) {
            evalFile = licFile;
         }

         if (this.compareTo(installationExpiryDate, lastAccessedDate) <= 0) {
            hideAgreement = false;
         }

         if (this.GUI) {
            try {
               if (standardEvalFile.exists() && !hideAgreement) {
                  this.frame = new LUIGeneral(title, this.lFilePath, this.valid, evalFile, true);
               } else if (!hideAgreement) {
                  this.frame = new LUIGeneral(title, this.lFilePath, this.valid);
               }

               if (!hideAgreement) {
                  this.frame.setVisible(true);
                  this.frame.addWindowListener(new WindowAdapter() {
                     @Override
                     public void windowClosing(WindowEvent evt) {
                        System.exit(0);
                     }
                  });

                  while (!this.frame.isValidationOk()) {
                     try {
                        Thread.sleep(1000L);
                     } catch (Exception var23) {
                     }
                  }

                  this.valid = this.frame.getValidation();
               } else {
                  this.validateWithoutAgreement(this.lFilePath, evalFile, userName);
               }
            } catch (UnsupportedOperationException var25) {
               System.out.println(ToolsUtils.getString("UnsupportedOperationException detected. Continuing in the command line mode..."));
               this.validateInCommandLine(standardEvalFile, hideAgreement, this.lFilePath, evalFile, userName);
            } catch (Throwable var26) {
               var26.printStackTrace();
               this.validateInCommandLine(standardEvalFile, hideAgreement, this.lFilePath, evalFile, userName);
            }
         } else {
            this.validateInCommandLine(standardEvalFile, hideAgreement, this.lFilePath, evalFile, userName);
         }
      }
   }

   private void validateInCommandLine(File standardEvalFile, boolean hideAgreement, String lFilePath, String evalFile, String userName) {
      if (standardEvalFile.exists() && !hideAgreement) {
         this.cmdClass = new CMDClass(lFilePath, this.valid, evalFile, true);
      } else if (!hideAgreement) {
         this.cmdClass = new CMDClass(lFilePath, this.valid);
      }

      if (!hideAgreement) {
         this.cmdClass.invokeInCMD();
         this.valid = this.cmdClass.getValidation();
      } else {
         this.validateWithoutAgreement(lFilePath, evalFile, userName);
      }
   }

   private void validateWithoutAgreement(String lFilePath, String licenseFile, String userName) {
      boolean del = false;
      if (this.valid == null) {
         this.valid = Validation.getInstance();
      }

      if (userName == null) {
         del = true;
         this.cmdClass = new CMDClass();
         userName = (String)this.cmdClass.getUserList(licenseFile).elementAt(0);
      }

      boolean success = this.valid.doValidation(lFilePath, userName, licenseFile, false, false);
      if (success) {
         this.valid.copyLicenseFile(lFilePath, licenseFile);
         boolean allow = true;

         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            allow = util.allowFreeAfterExpiry();
         } catch (Exception var8) {
         }

         if (del && !this.valid.getUserType().equals("F")) {
            new File(licenseFile).delete();
         } else if (this.valid.getUserType().equals("F") && !allow) {
            new File(licenseFile).delete();
         }
      }
   }

   private void nonXWindowRegister() {
      this.cmdClass = new CMDClass(this.lFilePath, this.valid);
      this.cmdClass.nonXWindowRegister();
      this.valid = this.cmdClass.getValidation();
   }

   private void licenseUpgrade() {
      this.cmdClass = new CMDClass(this.lFilePath, this.valid);
      this.cmdClass.invokeInCMD();
      this.valid = this.cmdClass.getValidation();
   }

   public boolean isBare() {
      return this.valid != null ? this.valid.isVRTUser() : false;
   }

   public String getUserType() {
      return this.valid == null ? null : this.valid.getUserType();
   }

   public int getType() {
      return this.valid == null ? -1 : this.valid.getType();
   }

   public String getTypeString() {
      return this.valid == null ? null : this.valid.getTypeString();
   }

   public int getProductCategory() {
      return this.valid == null ? -1 : this.valid.getProductCategory();
   }

   public String getProductCategoryString() {
      return this.valid == null ? null : this.valid.getProductCategoryString();
   }

   public String getUserName() {
      return this.valid == null ? null : this.valid.getUserName();
   }

   public String getCompanyName() {
      return this.valid == null ? null : this.valid.getCompanyName();
   }

   public String getProductName() {
      return this.valid == null ? null : this.valid.getProductName();
   }

   public String getProductVersion() {
      return this.valid == null ? null : this.valid.getProductVersion();
   }

   public String getEvaluationExpiryDate() {
      return this.valid == null ? null : this.valid.getEvaluationExpiryDate();
   }

   public long getEvaluationDays() {
      return this.valid == null ? 0L : this.valid.getEvaluationDays();
   }

   public String getUserInfoJson() {
      return this.valid == null ? null : this.valid.getUserInfoJson();
   }

   public String getAllModulesAsJson(boolean includeOnlyLicenseModules) {
      return this.valid == null ? null : this.valid.getAllModulesAsJson(includeOnlyLicenseModules);
   }

   public ArrayList<HashMap<String, Properties>> getAllModuleProperties(boolean includeOnlyLicenseModules) {
      return this.valid == null ? null : this.valid.getAllModuleProperties(includeOnlyLicenseModules);
   }

   public Properties getModuleProperties(String moduleName) {
      return this.valid == null ? null : this.valid.getModuleProperties(moduleName);
   }

   public ArrayList getAllModules() {
      return this.valid == null ? null : this.valid.getAllModules();
   }

   public boolean isModulePresent(String moduleName) {
      return this.valid == null ? false : this.valid.isModulePresent(moduleName);
   }

   public void showRegistrationScreen(LookAndFeel laf) {
      try {
         this.frame = new LUIGeneral(this.title, this.lFilePath, this.valid);
         this.frame.setValidation(true);
         this.frame.showSecond(true);
         UIManager.setLookAndFeel(laf);
         SwingUtilities.updateComponentTreeUI(this.frame);

         while (!this.frame.isValidationOk()) {
            try {
               Thread.sleep(1000L);
            } catch (Exception var3) {
            }
         }

         this.valid = this.frame.getValidation();
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public boolean invokeRegistrationScreen(LookAndFeel laf) {
      try {
         this.frame = new LUIGeneral(this.title, this.lFilePath, this.valid);
         this.frame.setValidation(false);
         this.frame.showSecond(true);
         UIManager.setLookAndFeel(laf);
         SwingUtilities.updateComponentTreeUI(this.frame);

         while (!this.frame.isValidationOk()) {
            try {
               Thread.sleep(1000L);
            } catch (Exception var3) {
            }
         }

         this.valid = this.frame.getValidation();
         return true;
      } catch (Exception var4) {
         var4.printStackTrace();
         return false;
      }
   }

   void showLicenseScreen() {
      if (this.GUI) {
         try {
            this.frame = new LUIGeneral(this.title, this.lFilePath, this.valid);
            this.frame.showSecond(false);

            while (!this.frame.isValidationOk()) {
               try {
                  Thread.sleep(1000L);
               } catch (Exception var2) {
               }
            }

            this.valid = this.frame.getValidation();
         } catch (Error var3) {
            this.cmdClass = new CMDClass(this.lFilePath, this.valid);
            this.cmdClass.invokeInCMD();
            this.valid = this.cmdClass.getValidation();
         }
      } else {
         this.cmdClass = new CMDClass(this.lFilePath, this.valid);
         this.cmdClass.invokeInCMD();
         this.valid = this.cmdClass.getValidation();
      }
   }

   public void initalizeForLauncher(String title, String dir, boolean displayFlag) {
      this.GUI = displayFlag;
      if (dir != null) {
         this.lFilePath = dir;
      }

      this.title = title;
   }

   int compareTo(Date date1, Date date2) {
      long thisTime = date1.getTime();
      long anotherTime = date2.getTime();
      return thisTime < anotherTime ? -1 : (thisTime == anotherTime ? 0 : 1);
   }

   public String getUserTypeString() {
      if (this.valid == null) {
         return null;
      } else if (this.valid.getUserType().equals("T")) {
         return "Trial";
      } else if (this.valid.getUserType().equals("R")) {
         Properties userTypeProp = this.valid.getModuleProperties("LicenseDetails");
         return userTypeProp != null && userTypeProp.getProperty("licenseusertype") != null ? userTypeProp.getProperty("licenseusertype") : "Registered";
      } else {
         return this.valid.getUserType().equals("F") ? "Free" : this.valid.getUserType();
      }
   }

   public String getAMSExpiry() {
      return this.valid != null && this.valid.getModuleProperties("AMS") != null ? this.valid.getModuleProperties("AMS").getProperty("Expiry") : null;
   }

   public String getCustomUserType() {
      return this.valid != null
            && this.valid.getModuleProperties("LicenseDetails") != null
            && this.valid.getModuleProperties("LicenseDetails").getProperty("licenseusertype") != null
         ? this.valid.getModuleProperties("LicenseDetails").getProperty("licenseusertype")
         : null;
   }
}
