package com.adventnet.tools.prevalent;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.util.Calendar;
import java.util.Date;
import java.util.StringTokenizer;
import java.util.Vector;

public final class CMDClass {
   private boolean accepted = false;
   private boolean free = false;
   private String userName;
   private String licenseFile;
   private String home;
   private String licFile;
   private String licFilePath;
   private String lFilePath = "";
   private File freeFile = new File(LUtil.getDir() + LUtil.getLicenseDir() + File.separator + "Free.xml");
   private String userType = null;
   private String companyName;
   private String key;
   private Validation valid = null;
   private String invalidFile = "Invalid License File";
   private String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
   private boolean evalStandard = false;
   private String defaultEvalFilePath = null;
   String[] users = null;
   Vector userVec = new Vector();

   public CMDClass() {
   }

   public Vector getUserList(String fileUrl) {
      this.users = LUtil.getUserArray(fileUrl);
      if (this.users != null) {
         for (int i = 0; i < this.users.length; i++) {
            this.userVec.add(this.users[i]);
         }
      }

      return this.userVec;
   }

   public CMDClass(String dir, Validation val) {
      this.valid = val;
      this.lFilePath = dir;
   }

   public CMDClass(String dir, Validation val, String filePath, boolean policy) {
      this.valid = val;
      this.lFilePath = dir;
      this.evalStandard = policy;
      this.defaultEvalFilePath = filePath;
   }

   public void invokeInCMD() {
      try {
         if (System.getProperty("WEB_LICENSE_CHECK") == null) {
            Indication indicate = Indication.getInstance();
            if (!indicate.isAgreementHide()) {
               this.aggrement();
            }

            this.home = LUtil.getDir();
            this.licFile = LUtil.getLicenseDir();
            this.licFilePath = this.licFile + File.separator + "StandardEvaluation.xml";
            File f = new File(this.licFilePath);
            this.valid = Validation.getInstance();
            String uType = this.valid.getUserType();
            if (!indicate.isAgreementHide()) {
               if (f.exists() && uType != null && uType.equals("T")) {
                  ConsoleOut.println("Do you accept the LICENSE AGREEMENT   (y/n)");
                  ConsoleOut.println("(OR) Want to continue in FREE mode   (free)");
               } else {
                  ConsoleOut.println("Do you accept the LICENSE AGREEMENT   (y/n)");
               }
            }

            this.userChoice();
            if (this.hasAccepted()) {
               this.registration();
               this.getRegistered(this.userName, this.licenseFile);
            }

            if (this.isFree()) {
               boolean success = this.valid.doValidation(this.home, "Evaluation User", this.licFilePath, false, false);
               if (success) {
                  this.valid.copyLicenseFile(this.home, this.licFilePath);
               }
            }
         }
      } catch (Exception var5) {
         LUtil.showCMDError("ERROR CODE : 485", this.invalidFile, this.contactMesg, 485);
      }
   }

   public void nonXWindowRegister() {
      try {
         this.registration();
         if (this.userType == null) {
            if (this.valid == null) {
               this.valid = Validation.getInstance();
            }

            boolean bool = this.valid.isRegisteredFile(this.licenseFile, this.userName, false);
            if (!bool) {
               return;
            }
         }

         this.getRegistered(this.userName, this.licenseFile);
      } catch (Exception var2) {
         LUtil.showCMDError("ERROR CODE : 486", this.invalidFile, this.contactMesg, 486);
      }
   }

   private void aggrement() {
      String filePath = this.lFilePath + File.separator + "LICENSE_AGREEMENT";
      File f = new File(filePath);
      if (!f.exists()) {
         try {
            Indication util = Indication.getInstance();
            f = util.getTheFile("LICENSE_AGREEMENT");
         } catch (Exception var6) {
            ConsoleOut.println("Error while reading license agreement");
         }
      }

      try {
         RandomAccessFile license = new RandomAccessFile(f, "r");
         String s = "";

         for (int i = 0; s != null; s = license.readLine()) {
            ConsoleOut.println(s);
            if (++i > 21) {
               i = 0;
               ConsoleOut.println("\t\t\t\t\tPress Enter to continue...");
               System.in.read();
               System.in.skip(System.in.available());
            }
         }

         license.close();
      } catch (Exception var7) {
         System.err.println(var7.toString());
      }
   }

   String getTheString(Date dd) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(dd);
      String year = new Integer(cal.get(1)).toString();
      String month = new Integer(cal.get(2)).toString();
      String day = new Integer(cal.get(5)).toString();
      return year + " " + month + " " + day;
   }

   private void userChoice() {
      try {
         Indication indicate = Indication.getInstance();
         String input = null;
         if (indicate.isAgreementHide()) {
            input = "y";
         } else {
            input = this.getInput();
         }

         if (input.equalsIgnoreCase("y")) {
            this.accepted = true;
         } else if (input.equalsIgnoreCase("n")) {
            System.exit(0);
         } else if (input.equalsIgnoreCase("free")) {
            this.free = true;
         } else {
            ConsoleOut.print("\nWrong input. Please re-enter");
            ConsoleOut.println("\t Press (y) to accept or (n) to cancel");
            this.userChoice();
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   private String getInput() {
      String inpStr = null;

      try {
         BufferedReader bufred = new BufferedReader(new InputStreamReader(System.in));
         inpStr = bufred.readLine().trim();
      } catch (Exception var3) {
         System.err.println(var3.toString());
      }

      return inpStr;
   }

   private boolean hasAccepted() {
      return this.accepted;
   }

   private boolean isFree() {
      return this.free;
   }

   private void registration() {
      String standardBackward = "\n\nPress t to start the product in Evaluation mode\n      l to provide the User Name and License File path\n      r if you are a registered user of the product with a license key,select this option and proceed for entering old license key \n      e to  Exit\nChoose an Option :: ";
      String standard = "\n\nPress t to start the product in Evaluation mode\n      l to provide the User Name and License File path\n      e to  Exit\nChoose an Option :: ";
      String generalBackward = "\n\nPress l to provide the User Name and License File path\n      r if you are a registered user of the product with a license key,select this option and proceed for entering old license key \n      e to  Exit\nChoose an Option :: ";
      String general = "\n\nPress 1 to provide the User Name and License File path\n      2 to  Exit\nChoose an Option :: ";
      String free = "\n\nPress f to start the product in Free mode\n      l to provide the User Name and License File path\n      e to  Exit\nChoose an Option :: ";
      String freeAndStandard = "\n\nPress f to start the product in Free mode\n      t to start the product in Evaluation mode\n      l to provide the User Name and License File path\n      e to  Exit\nChoose an Option :: ";
      boolean backward = LUtil.getBackwardSupport();
      if (this.evalStandard) {
         if (backward) {
            this.display(standardBackward);
         } else if (this.freeFile.exists()) {
            this.display(freeAndStandard);
         } else {
            this.display(standard);
         }
      } else if (backward) {
         this.display(generalBackward);
      } else if (this.freeFile.exists()) {
         this.display(free);
      } else {
         this.display(general);
      }

      String input = this.getInput();
      if (input.equalsIgnoreCase("t") && this.evalStandard) {
         this.userName = "Evaluation User";
         this.licenseFile = this.defaultEvalFilePath;
      } else if (input.equalsIgnoreCase("f") && this.freeFile.exists()) {
         this.userName = "Evaluation User";
         this.licenseFile = this.freeFile.toString();
      } else if (!input.equalsIgnoreCase("l") && !input.equals("1")) {
         if (input.equalsIgnoreCase("r") && backward) {
            ConsoleOut.print("\nEnter User Name\t : ");
            this.userName = this.getInput();
            ConsoleOut.print("\nEnter Company Name\t : ");
            this.companyName = this.getInput();
            ConsoleOut.print("\nEnter the Registered user Key : ");
            this.key = this.getInput();
            StringBuffer buffer = new StringBuffer();
            StringTokenizer st = new StringTokenizer(this.key, "-");

            while (st.hasMoreTokens()) {
               buffer.append(st.nextToken());
            }

            this.key = buffer.toString();
            this.userType = "R";
         } else if (!input.equalsIgnoreCase("e") && !input.equals("2")) {
            ConsoleOut.println("\nWrong input. Please re-try ...");
            this.registration();
         } else {
            System.exit(0);
         }
      } else {
         if (LUtil.isTrialMacBased()) {
            this.displayIDDetails();
            ConsoleOut.println("\n\nDo you want to continue (y/n)");
            this.userChoice();
            if (!this.hasAccepted()) {
               return;
            }
         }

         ConsoleOut.print("\nEnter User Name\t : ");
         this.userName = this.getInput();
         ConsoleOut.print("\nEnter The License File path : ");
         this.licenseFile = this.getInput();
      }
   }

   private void display(String str) {
      try {
         ConsoleOut.print("\n\t******* REGISTRATION ******* \nHOST NAME IS " + Indication.getInstance().getLocalHostName() + str);
      } catch (Exception var3) {
      }
   }

   private void getRegistered(String userName, String licenseFile) {
      if (this.valid == null) {
         this.valid = Validation.getInstance();
      }

      if (this.userType == null) {
         boolean success = this.valid.doValidation(this.lFilePath, userName, licenseFile, false);
         if (success) {
            this.valid.copyLicenseFile(this.lFilePath, licenseFile);
            if (this.evalStandard) {
               new File(licenseFile).delete();
            }
         }
      } else {
         this.valid.doOldValidation(userName, this.companyName, null, this.userType, this.key, false);
      }
   }

   public Validation getValidation() {
      return this.valid;
   }

   private void displayIDDetails() {
      File filePath = LUtil.getTheDetailsFile(this.getClass());
      String ID = LUtil.getUniqueID();
      ConsoleOut.println("\n\n" + ID + "\n\n");

      try {
         RandomAccessFile license = new RandomAccessFile(filePath.toString(), "r");
         String s = "";

         for (int i = 0; s != null; s = license.readLine()) {
            ConsoleOut.println(s);
            if (++i > 21) {
               i = 0;
               ConsoleOut.println("\t\t\t\t\tPress Enter to continue...");
               System.in.read();
               System.in.skip(System.in.available());
            }
         }

         license.close();
      } catch (Exception var6) {
         ConsoleOut.println("Unable to read Unique ID details in command line");
      }
   }
}
