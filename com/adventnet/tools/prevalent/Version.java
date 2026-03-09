package com.adventnet.tools.prevalent;

import java.io.Serializable;

public class Version implements Serializable {
   private static final long serialVersionUID = 3487495895819333L;
   private int[] pVersion = null;
   private int[] pType = null;
   private int[] pID = null;

   Version() {
   }

   void setVersion(int[] version) {
      this.pVersion = version;
   }

   int[] getVersion() {
      return this.pVersion;
   }

   void setType(int[] type) {
      this.pType = type;
   }

   int[] getType() {
      return this.pType;
   }

   void setID(int[] id) {
      this.pID = id;
   }

   int[] getID() {
      return this.pID;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("\nVersion :" + new String(Encode.revShiftBytes(this.pVersion)));
      buf.append("\nType :" + new String(Encode.revShiftBytes(this.pType)));
      buf.append("\nID :" + new String(Encode.revShiftBytes(this.pID)));
      return buf.toString();
   }
}
