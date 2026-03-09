package com.adventnet.tools.prevalent;

import java.io.Serializable;
import java.util.ArrayList;

public class Product implements Serializable {
   private static final long serialVersionUID = 3487495895819222L;
   private int[] id = null;
   private int[] productLicenseType = null;
   private int[] productCategory = null;
   private ArrayList componentsVector = null;

   Product() {
      this.componentsVector = new ArrayList();
   }

   public void setID(int[] id) {
      this.id = id;
   }

   public int[] getID() {
      return this.id;
   }

   void setProductLicenseType(int[] pLType) {
      this.productLicenseType = pLType;
   }

   public int[] getProductLicenseType() {
      return this.productLicenseType;
   }

   void setProductCategory(int[] pLCategory) {
      this.productCategory = pLCategory;
   }

   public int[] getProductCategory() {
      return this.productCategory;
   }

   void addComponent(Component comp) {
      this.componentsVector.add(comp);
   }

   public ArrayList getComponents() {
      return this.componentsVector;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("\n ID:" + new String(Encode.revShiftBytes(this.id)));
      buf.append("\n Product License Type:" + new String(Encode.revShiftBytes(this.productLicenseType)));
      buf.append("\n Product License Category:" + new String(Encode.revShiftBytes(this.productCategory)));
      int size = this.componentsVector.size();

      for (int i = 0; i < size; i++) {
         Component comp = (Component)this.componentsVector.get(i);
         buf.append("\n" + comp);
      }

      return buf.toString();
   }
}
