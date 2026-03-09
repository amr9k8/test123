package com.adventnet.tools.prevalent;

import java.util.ArrayList;

public class DataClass {
   private ArrayList usersMap = null;
   private ArrayList userNameList = null;
   private ArrayList licenseeMap = null;
   private ArrayList pCategoryArr = null;
   private ArrayList pTypeArr = null;
   private StringBuffer wholeBuffer = null;
   private String licFileKey = null;
   private int userSize = 0;
   private int detailSize = 0;

   public DataClass(ArrayList users, ArrayList licDetails, ArrayList userNameList, String key, StringBuffer buf) {
      this.usersMap = users;
      this.userNameList = userNameList;
      this.licenseeMap = licDetails;
      this.licFileKey = key;
      this.wholeBuffer = buf;
      this.userSize = this.usersMap.size();
      this.detailSize = this.licenseeMap.size();
      this.pCategoryArr = new ArrayList();
      this.pTypeArr = new ArrayList();
   }

   public StringBuffer getWholeKeyBuffer() {
      return this.wholeBuffer;
   }

   public ArrayList getUsers() {
      return this.usersMap;
   }

   public ArrayList getUserList() {
      return this.userNameList;
   }

   public ArrayList getDetails() {
      return this.licenseeMap;
   }

   public User getUserObject(String userName) {
      int index = this.usersMap.indexOf(userName);
      return index == -1 ? null : (User)this.usersMap.get(index + 1);
   }

   public Details getDetails(String iD) {
      int detailObjIndex = this.licenseeMap.indexOf(iD);
      return detailObjIndex == -1 ? null : (Details)this.licenseeMap.get(detailObjIndex + 1);
   }

   public Details getDetail(String product, String type, String category) {
      int size = this.licenseeMap.size();

      for (int i = 1; i < size; i += 2) {
         Details detail = (Details)this.licenseeMap.get(i);
         String prod = detail.getProductName();
         String prodType = detail.getProductLicenseType();
         String categ = detail.getProductCategory();
         if (prod.equals(product) && type.equals(prodType) && categ.equals(category)) {
            return detail;
         }
      }

      return null;
   }

   public ArrayList getProductCategoryArray() {
      int size = this.licenseeMap.size();

      for (int i = 1; i < size; i += 2) {
         Details detail = (Details)this.licenseeMap.get(i);
         String categ = detail.getProductCategory();
         if (!this.pCategoryArr.contains(categ)) {
            this.pCategoryArr.add(categ);
         }
      }

      return this.pCategoryArr;
   }

   public ArrayList getProductTypeArray() {
      int size = this.licenseeMap.size();

      for (int i = 1; i < size; i += 2) {
         Details detail = (Details)this.licenseeMap.get(i);
         String type = detail.getProductLicenseType();
         if (!this.pTypeArr.contains(type)) {
            this.pTypeArr.add(type);
         }
      }

      return this.pTypeArr;
   }

   public String getLicenseFileKey() {
      return this.licFileKey;
   }

   @Override
   public String toString() {
      int size = this.licenseeMap.size();

      for (int i = 1; i < size; i += 2) {
         Details detail = (Details)this.licenseeMap.get(i);
         String prod = detail.getProductName();
         String prodType = detail.getProductLicenseType();
         String categ = detail.getProductCategory();
         System.out.println("\n\n***Licensee Details***: " + detail);
      }

      return null;
   }
}
