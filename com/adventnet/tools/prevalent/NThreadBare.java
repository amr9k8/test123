package com.adventnet.tools.prevalent;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.util.Date;

public final class NThreadBare {
   private boolean accepted = false;
   private String title = null;
   private boolean GUI = true;
   private String lFilePath = "";
   private boolean rtuser = false;
   private String userName;
   private String companyName;
   private String key;
   private String trialName;
   private String email;
   private int type;
   private String contactMesg = "\n\n"
      + ToolsUtils.getString(
         "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com"
      )
      + "\n\n";
   String invalidKeyMesg = ToolsUtils.getString("Invalid License");

   public NThreadBare() {
   }

   public NThreadBare(String title) {
      this(title, null, true);
   }

   public NThreadBare(String title, boolean displayFlag) {
      this(title, null, displayFlag);
   }

   public NThreadBare(String title, String dir) {
      this(title, dir, true);
   }

   public NThreadBare(String title, String dir, boolean displayFlag) {
      this.GUI = displayFlag;
      if (dir != null) {
         this.lFilePath = dir;
      }

      this.title = title;
   }

   public void initalize(String title, String dir, boolean displayFlag) {
      this.GUI = displayFlag;
      if (dir != null) {
         this.lFilePath = dir;
      }

      this.title = title;
      Clientele.getInstance();
      String sr = Clientele.getTheRegisterCheck();
      if (sr.equals("exception")) {
         if (this.GUI) {
            LUtil.showError("ERROR CODE : 206", this.invalidKeyMesg, this.contactMesg, "Error", 206);
         } else {
            System.out.println("ERROR CODE : 206\n" + this.invalidKeyMesg + this.contactMesg);
         }
      } else {
         NVariegation v = NVariegation.getInstance();
         if (sr.equals("R")) {
            if (v.readFile()) {
               if (Clientele.getInstance().checkExpiry()) {
                  this.rtuser = true;
               } else {
                  LUtil.showError("", "License period has Expired", this.contactMesg, "Information", -4);
                  this.rtuser = false;
               }
            }
         } else {
            Clientele.getInstance();
            if (Clientele.getIsFirstTimeUser() && v.readFile()) {
               Clientele client = Clientele.getInstance();
               boolean cust = client.getClienteleState();
               if (cust) {
                  boolean reg = Boolean.valueOf(System.getProperty("Register"));
                  if (reg) {
                     this.nonXWindowRegister();
                  } else {
                     long l = this.getDays(client.getEvaluationExpiryDate());
                     if (l != 0L) {
                        System.out.println(ToolsUtils.getString("This evaluation copy will be valid for") + " " + l + " " + ToolsUtils.getString("day(s)"));
                     } else {
                        System.out.println(ToolsUtils.getString("Today is the last day for evaluation"));
                     }

                     this.rtuser = true;
                  }
               }

               if (client.getRegister()) {
               }
            }
         }
      }
   }

   public boolean isBare() {
      return this.rtuser;
   }

   private void nonXWindowRegister() {
      Clientele.getInstance();
      if (!Clientele.getTheRegisterCheck().equals("R")) {
         this.GUI = false;
         this.commandLineRegistration();
         if (this.getUserType().equals("T")) {
            return;
         }

         this.getRegistered(this.getUserType());
      }
   }

   public void getRegistered(String userType) {
      Formalize form = Formalize.getInstance();
      if (userType.equals("T")) {
         this.rtuser = form.doFormalize(
            this.email.substring(0, this.email.indexOf("@")), this.email.substring(this.email.indexOf("@") + 1), this.email, userType, this.key, this.GUI
         );
      } else if (userType.equals("R")) {
         this.rtuser = form.doFormalize(this.userName, this.companyName, this.email, userType, this.key, this.GUI);
      }

      if (this.key.length() == 24) {
         this.setType(form.getType(this.key));
      } else if (this.key.length() == 20) {
         this.setType(form.getOldLType());
      }
   }

   public long getDays(Date d) {
      try {
         long expirytimeinmillis = d.getTime();
         Date currentdate = new Date();
         long currenttimeinmillis = currentdate.getTime();
         long difference = expirytimeinmillis - currenttimeinmillis;
         return difference / 86400000L;
      } catch (Exception var11) {
         return -1L;
      }
   }

   public long getEvaluationDays() {
      Clientele client = Clientele.getInstance();
      return this.getDays(client.getEvaluationExpiryDate());
   }

   public void registration() {
      try {
         System.out
            .print(
               "\n\t******* REGISTRATION ******* \nHOST NAME IS "
                  + Indication.getInstance().getLocalHostName()
                  + "\n\nPress r to  Register\n      t for Trial Copy\n      e to  Exit\nChoose an Option :: "
            );
         String input = this.getInput();
         if (input.equalsIgnoreCase("r")) {
            System.out.print("\nPlease Enter User Name\t : ");
            this.userName = this.getInput();
            System.out.print("\nPlease Enter Company Name\t : ");
            this.companyName = this.getInput();
            System.out.print("\nPlease Enter the Registered user Key : ");
            this.key = this.getInput();
            this.trialName = "R";
         } else if (input.equalsIgnoreCase("t")) {
            System.out.print("\nPlease Enter the Email ID\t : ");
            this.email = this.getInput();
            System.out.print("\nPlease Enter the Trial user Key : ");
            this.key = this.getInput();
            this.trialName = "T";
         } else if (input.equalsIgnoreCase("e")) {
            System.exit(0);
         } else {
            System.out.println("\nWrong input. Please re-try ...");
            this.registration();
         }

         if (!this.trialName.equals("R") || this.userName != null && !this.userName.trim().equals("")) {
            if (!this.trialName.equals("R") || this.companyName != null && !this.companyName.trim().equals("")) {
               if (this.key == null || this.key.trim().equals("") || this.key.trim().length() < 20 || this.key.trim().length() > 24) {
                  System.out.println(ToolsUtils.getString("Invalid License key"));
                  this.registration();
               }
            } else {
               System.out.println(ToolsUtils.getString("Invalid company name"));
               this.registration();
            }
         } else {
            System.out.println(ToolsUtils.getString("Invalid user name"));
            this.registration();
         }
      } catch (Exception var2) {
      }
   }

   public void commandLineRegistration() {
      try {
         System.out
            .print(
               "\n\t******* REGISTRATION ******* \nHOST NAME IS "
                  + Indication.getInstance().getLocalHostName()
                  + "\n\nPress r to  Register\n      e to  Exit\nChoose an Option :: "
            );
         String input = this.getInput();
         if (input.equalsIgnoreCase("r")) {
            System.out.print("\nPlease Enter User Name\t : ");
            this.userName = this.getInput();
            System.out.print("\nPlease Enter Company Name\t : ");
            this.companyName = this.getInput();
            System.out.print("\nPlease Enter the Registered user Key : ");
            this.key = this.getInput();
            this.trialName = "R";
         } else if (input.equalsIgnoreCase("e")) {
            System.exit(0);
         } else {
            System.out.println("\nWrong input. Please re-try ...");
            this.commandLineRegistration();
         }
      } catch (Exception var2) {
      }
   }

   private String getInput() {
      byte[] inpByte = new byte[100];
      String inpStr = "";

      try {
         System.in.read(inpByte);
         inpStr = new String(inpByte).trim();
      } catch (Exception var4) {
      }

      return inpStr;
   }

   private String getUserType() {
      return this.trialName;
   }

   public void aggrement() {
      String filePath = this.lFilePath + "LICENSE_AGREEMENT";

      try {
         RandomAccessFile license = new RandomAccessFile(filePath, "r");
         String s = "";

         for (int i = 0; s != null; s = license.readLine()) {
            System.out.println(s);
            if (++i > 21) {
               i = 0;
               System.out.println("\t\t\t\t\tPress Enter to continue...");
               System.in.read();
               System.in.skip(System.in.available());
            }
         }

         license.close();
      } catch (Exception var5) {
         System.err.println(var5.toString());
      }
   }

   private void getUniqueID() {
   }

   private void idDetails(String path, String ID) {
      String filePath = path + "LICENSE_DETAILS";

      try {
         RandomAccessFile license = new RandomAccessFile(filePath, "r");
         String s = "";
         int i = 0;
         System.out.println("\n\n" + ID + "\n\n");

         for (; s != null; s = license.readLine()) {
            System.out.println(s);
            if (++i > 21) {
               i = 0;
               System.out.println("\t\t\t\t\tPress Enter to continue...");
               System.in.read();
               System.in.skip(System.in.available());
            }
         }

         license.close();
      } catch (Exception var7) {
         System.out.println("Unable to read Unique ID details in command line");
         var7.printStackTrace();
      }
   }

   private String execute(String s) {
      try {
         Process p = Runtime.getRuntime().exec(s);
         InputStream input = p.getInputStream();
         BufferedReader reader = new BufferedReader(new InputStreamReader(input));
         String buf = "";

         while (true) {
            String temp = reader.readLine();
            if (temp == null) {
               break;
            }

            if (temp.startsWith("Your")) {
               buf = temp;
               break;
            }
         }

         return buf;
      } catch (Exception var7) {
         var7.printStackTrace();
         return "";
      }
   }

   public void userChoice() {
      String input = this.getInput();
      if (input.equalsIgnoreCase("y")) {
         this.accepted = true;
      } else if (input.equalsIgnoreCase("n")) {
         System.exit(0);
      } else {
         System.out.print("\nWrong input. Please re-enter");
         System.out.println("\t Press (y) to accept or (n) to cancel");
         this.userChoice();
      }
   }

   public boolean hasAccepted() {
      return this.accepted;
   }

   public void setUserName(String uname) {
      this.userName = uname;
   }

   public void setCompanyName(String company) {
      this.companyName = company;
   }

   public void setEmailID(String emailID) {
      this.email = emailID;
   }

   public void setKey(String lkey) {
      this.key = lkey;
   }

   private void setType(int i) {
      this.type = i;
   }

   public int getType() {
      if (this.type == 0) {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
               return this.type;
            }

            if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
               return this.type;
            }
         } catch (Exception var4) {
         }
      }

      return this.type;
   }
}
