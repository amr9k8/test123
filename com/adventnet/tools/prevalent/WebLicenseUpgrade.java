package com.adventnet.tools.prevalent;

import java.io.File;
import java.util.ArrayList;
import java.util.Properties;

public class WebLicenseUpgrade {
   private String licensePath = null;
   private String home = ".";
   private String license_dir = "classes";
   boolean status = false;
   private User user = null;
   private DataClass data = null;
   private String reason = null;
   private String userName = null;

   public WebLicenseUpgrade(String home, String license_dir, String licensePath) {
      if (home != null) {
         this.home = home;
      }

      if (license_dir != null) {
         this.license_dir = license_dir;
      }

      if (licensePath != null) {
         this.licensePath = licensePath;
      }
   }

   public boolean isValidLicense() {
      File f = new File(this.licensePath);
      if (f.exists()) {
         InputFileParser parse = null;

         try {
            parse = new InputFileParser(this.licensePath);
            this.data = parse.getDataClass();
            ArrayList userList = this.data.getUserList();
            if (userList == null || userList.isEmpty()) {
               this.reason = "PARSE ERROR";
               return false;
            }
         } catch (Exception var7) {
            this.reason = "PARSE ERROR";
            return false;
         }

         String[] users = LUtil.getUserArray(this.licensePath);
         if (users != null) {
            for (int i = 0; i < users.length; i++) {
               System.out.println("User Name : " + users[i]);
            }
         }

         Validation valid = Validation.getInstance();

         try {
            String user = users[0];
            LUtil.setISMP(true);
            LUtil.setLicenseDir(this.license_dir);
            this.status = valid.doValidation(this.home, user, this.licensePath, false, false);
         } catch (Exception var6) {
            System.out.println("Message : Invalid License File ");
         }

         if (this.status) {
            valid.copyLicenseFile(this.home, this.licensePath);
         }
      }

      return this.status;
   }

   private String getReason() {
      return this.reason;
   }

   public Properties getErrorMessage() {
      String reason = "";
      if (this.getReason() != null) {
         reason = this.getReason();
      }

      String error_code = "";
      if (LUtil.getErrorCode() != null) {
         error_code = LUtil.getErrorCode();
      }

      String error_message = "";
      if (LUtil.getErrorMessage() != null) {
         error_message = LUtil.getErrorMessage();
      }

      String detailed_error_message = "";
      if (LUtil.getDetailedErrorMessage() != null) {
         detailed_error_message = LUtil.getDetailedErrorMessage();
      }

      Properties p = new Properties();
      p.put("REASON", reason);
      p.put("ERROR_CODE", error_code);
      p.put("ERROR_MESSAGE", error_message);
      p.put("DETAILED_ERROR_MESSAGE", detailed_error_message);
      return p;
   }

   public Properties getOutputMessage() {
      Wield wield = Wield.getInstance();
      wield.validateInvoke("License Manager", this.license_dir, false);
      Properties p = new Properties();
      String user_type = "";
      String license_type = "";
      String license_category = "";
      String upgrade_message = "";
      if (wield.getUserType() != null) {
         user_type = wield.getUserType();
      }

      if (wield.getLicenseTypeString() != null) {
         license_type = wield.getLicenseTypeString();
      }

      if (wield.getProductCategoryString() != null) {
         license_category = wield.getProductCategoryString();
      }

      if (wield.getUserType().equals("R")) {
         upgrade_message = "Product Updated with Registered license.";
      }

      if (wield.getUserType().equals("F")) {
         upgrade_message = "Product Updated with Free license.";
      }

      p.put("USER_TYPE", user_type);
      p.put("LICENSE_TYPE", license_type);
      p.put("LICENSE_CATEGORY", license_category);
      p.put("MESSAGE", upgrade_message);
      return p;
   }

   public static void main(String[] args) {
      if (args.length != 3) {
         System.out.println("USAGE:::java WebLicenseUpgrade <home_dir> <license_dir> <license_file_path>");
         System.exit(1);
      }

      WebLicenseUpgrade lt = new WebLicenseUpgrade(args[0], args[1], args[2]);
      boolean status = lt.isValidLicense();
      if (!status) {
         System.out.println(lt.getErrorMessage());
         System.exit(1);
      }

      System.out.println(lt.getOutputMessage());
      System.exit(0);
   }
}
