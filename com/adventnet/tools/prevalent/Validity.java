package com.adventnet.tools.prevalent;

import java.util.ArrayList;

public class Validity {
   private User user = null;
   private String fileUrl = null;
   private DataClass data = null;
   private String reason = null;
   private String userName = null;

   Validity(String fileName) {
      this.fileUrl = fileName;
   }

   protected boolean process() {
      if (this.fileUrl == null) {
         this.reason = "Input License file not Found.";
         return false;
      } else {
         boolean isOk = false;
         InputFileParser parse = null;

         try {
            parse = new InputFileParser(this.fileUrl);
            this.data = parse.getDataClass();
            ArrayList userList = this.data.getUserList();
            if (userList == null || userList.isEmpty()) {
               this.reason = "The Trial Input file does not contain user";
               return false;
            }

            this.userName = (String)userList.get(0);
            this.user = this.data.getUserObject(this.userName);
            if (this.user == null) {
               this.reason = "The Trial Input file does not contain user";
               return false;
            }

            ArrayList idList = this.user.getIDs();
            if (idList.isEmpty()) {
               this.reason = "The Trial Input file does not contains the map ID";
               return false;
            }

            Details details = this.data.getDetails((String)idList.get(0));
            if (details == null) {
               this.reason = "The Trial Input file does not contains the details object";
               return false;
            }
         } catch (Exception var6) {
            this.reason = "PARSE_ERROR";
            return false;
         }

         return this.isValidFile();
      }
   }

   protected String getReason() {
      return this.reason;
   }

   private boolean isValidFile() {
      boolean ok = false;
      String company = this.user.getCompanyName();
      String mailID = this.user.getMailId();
      String macID = this.user.getMacId();
      String expiryDate = this.user.getExpiryDate();
      String numDays = this.user.getNumberOfDays();
      String evalDays = this.user.getNumberOfDays();
      String licenseType = this.user.getLicenseType();
      String noOfRTLicense = this.user.getNoOfRTLicense();
      String emailRestrict = this.user.getEmailRestrict();
      String genDate = this.user.getGeneratedDate();
      String maxEvalPeriod = this.user.getMaxTrialPeriod();
      String macPolicy = this.user.getTrialMACPolicy();
      String key = this.user.getKey();
      String returnKey = Encode.getKey(
         this.userName,
         company,
         mailID,
         macID,
         expiryDate,
         numDays,
         licenseType,
         null,
         null,
         null,
         null,
         noOfRTLicense,
         emailRestrict,
         genDate,
         maxEvalPeriod,
         macPolicy
      );
      if (key.equals(returnKey)) {
         ok = true;
         String wholeKey = this.data.getLicenseFileKey();
         String encodedKey = Encode.getFinalKey(this.data.getWholeKeyBuffer());
         if (encodedKey.equals(wholeKey)) {
            return true;
         } else {
            this.reason = "Invalid License File. File entries might have been changed.";
            return false;
         }
      } else {
         this.reason = "Invalid License File. File entries might have been changed.";
         return false;
      }
   }

   public static void main(String[] args) {
      if (args.length != 1) {
         System.out.println("The Usage: Validity <licensefilename>");
         System.exit(0);
      }

      Validity val = new Validity(args[0]);
      boolean bool = val.process();
      System.out.println("Is the file valid:" + bool);
      System.out.println("Is Error:" + val.getReason());
   }
}
