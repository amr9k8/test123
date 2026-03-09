package com.adventnet.tools.prevalent;

import java.util.ArrayList;
import java.util.Properties;

public class Details {
   private String id = null;
   private String product = null;
   private String version;
   private String productLicenseType = null;
   private String productCategory = null;
   private ArrayList componentsVector = null;
   private ArrayList nsCompVector = null;

   public Details() {
      this.componentsVector = new ArrayList();
      this.nsCompVector = new ArrayList();
   }

   public void setID(String id) {
      this.id = id;
   }

   public String getID() {
      return this.id;
   }

   public void setProductName(String pName) {
      this.product = pName;
   }

   public String getProductName() {
      return this.product;
   }

   public void setProductVersion(String pVersion) {
      this.version = pVersion;
   }

   public String getProductVersion() {
      return this.version;
   }

   public void setProductLicenseType(String pLType) {
      this.productLicenseType = pLType;
   }

   public String getProductLicenseType() {
      return this.productLicenseType;
   }

   public void setProductCategory(String pLCategory) {
      this.productCategory = pLCategory;
   }

   public String getProductCategory() {
      return this.productCategory;
   }

   public void addComponent(Component comp) {
      this.componentsVector.add(comp);
   }

   public ArrayList getComponents() {
      return this.componentsVector;
   }

   public boolean isComponentPresent(String componentName) {
      if (this.componentsVector != null) {
         int size = this.componentsVector.size();

         for (int i = 0; i < size; i++) {
            Component comp = (Component)this.componentsVector.get(i);
            String name = comp.getName();
            if (name.equals(componentName)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public Properties getComponentProperties(String componentName) {
      if (this.componentsVector == null) {
         return null;
      } else {
         int size = this.componentsVector.size();

         for (int i = 0; i < size; i++) {
            Component comp = (Component)this.componentsVector.get(i);
            String name = comp.getName();
            if (name.equals(componentName)) {
               Properties prop = new Properties();
               ArrayList list = comp.getProperties();
               int count = list.size();

               for (int j = 0; j < count; j += 2) {
                  Object key = list.get(j);
                  Object value = list.get(j + 1);
                  prop.put(key, value);
               }

               return prop;
            }
         }

         return null;
      }
   }

   public void addNSComponent(NSComponent nsComp) {
      this.nsCompVector.add(nsComp);
   }

   public ArrayList getNSComponents() {
      return this.nsCompVector;
   }
}
