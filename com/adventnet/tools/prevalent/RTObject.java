package com.adventnet.tools.prevalent;

import java.util.ArrayList;
import java.util.Properties;

public final class RTObject {
   private RTObject runtimeObj = null;
   private InputFileParser parser = null;
   private DataClass data = null;
   private Details details = null;
   private ArrayList components = null;
   private boolean rtuser = false;
   private String userType = null;

   public RTObject(String filePath, boolean flag) {
      this.doValidation(filePath, flag);
   }

   private void doValidation(String licenseFile, boolean mode) {
      InputFileParser parser = null;
      ArrayList ID = null;
      int map = -1;

      try {
         parser = new InputFileParser(licenseFile);
      } catch (Exception var19) {
         this.showError("ERROR CODE : 478", mode, 478);
         return;
      }

      DataClass data = parser.getDataClass();
      ArrayList users = data.getUserList();
      int noofUsers = users.size();

      for (int k = 0; k < noofUsers; k++) {
         String userName = (String)users.get(k);
         User user = data.getUserObject(userName);
         String company = user.getCompanyName();
         String mailID = user.getMailId();
         String macID = user.getMacId();
         String expiryDate = user.getExpiryDate();
         String evalDays = user.getNumberOfDays();
         this.userType = user.getLicenseType();
         String userKey = user.getKey();
         ID = user.getIDs();
         String returnKey = Encode.getKey(userName, company, mailID, macID, expiryDate, evalDays, this.userType, null, null, null, null);
         if (!userKey.equals(returnKey)) {
            this.showError("ERROR CODE : 477", mode, 477);
            return;
         }
      }

      String wholeKey = data.getLicenseFileKey();
      String encodedKey = Encode.getFinalKey(data.getWholeKeyBuffer());
      if (!wholeKey.equals(encodedKey)) {
         this.showError("ERROR CODE : 476", mode, 476);
      } else {
         try {
            Indication indicate = Indication.getInstance();
            indicate.deSerialize();
            map = indicate.getProductName();
            indicate.productNameDeSerialize();
            int prod = indicate.getProductNameInt();
            String regCheck = indicate.getTheRegCheck();
            if (map != prod) {
               this.showError("ERROR CODE : 475", mode, 475);
               return;
            }
         } catch (Exception var20) {
            this.showError("ERROR CODE : 474", mode, 474);
            return;
         }

         int idSize = ID.size();

         for (int j = 0; j < idSize; j++) {
            String mapID = (String)ID.get(j);
            Object obj = data.getDetails(mapID);
            if (obj == null) {
               this.showError("ERROR CODE : 473", mode, 473);
               return;
            }

            this.details = (Details)obj;
            this.components = this.details.getComponents();
         }

         String prdName = this.getProductName();
         int value = Laterality.getMapValue(prdName);
         if (value == -1) {
            value = Laterality.getHashCode(prdName);
         }

         if (map != value) {
            this.showError("ERROR CODE : 472", mode, 472);
         } else {
            this.rtuser = true;
         }
      }
   }

   public String getProductName() {
      return this.details.getProductName();
   }

   public String getProductVersion() {
      return this.details.getProductVersion();
   }

   public int getType() {
      return LUtil.getNewType(this.details.getProductLicenseType());
   }

   public String getTypeString() {
      return this.details.getProductLicenseType();
   }

   public int getProductCategory() {
      return LUtil.getNewCategory(this.details.getProductCategory());
   }

   public String getUserType() {
      return this.userType.equals("Runtime") ? "RT" : null;
   }

   public String getProductCategoryString() {
      return this.details.getProductCategory();
   }

   public boolean isModulePresent(String moduleName) {
      return this.details.isComponentPresent(moduleName);
   }

   public Properties getModuleProperties(String moduleName) {
      return this.details.getComponentProperties(moduleName);
   }

   private void showError(String code, boolean mode, int codInt) {
      String invalidFile = "Invalid License File";
      String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
      if (mode) {
         LUtil.showError(code, invalidFile, contactMesg, "Error", codInt);
      } else {
         LUtil.showCMDError(code, invalidFile, contactMesg, codInt);
      }
   }

   public boolean isBare() {
      return this.rtuser;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" Product Name :" + this.getProductName());
      buf.append(" Product Version:" + this.getProductVersion());
      buf.append(" Product License Type:" + this.getType());
      buf.append(" Product Category Type:" + this.getProductCategory());
      ArrayList list = this.details.getComponents();
      int size = list.size();

      for (int i = 0; i < size; i++) {
         Component comp = (Component)list.get(i);
         buf.append("Componet of Licensee Details :" + comp);
      }

      return buf.toString();
   }
}
