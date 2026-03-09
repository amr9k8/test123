package com.zoho.waf.agent.tip;

import java.util.Comparator;

public class ByteArrayComparator implements Comparator<byte[]> {
   public int compare(byte[] byteArray1, byte[] byteArray2) {
      return this.compareBytes(byteArray1, byteArray2);
   }

   private int compareBytes(byte[] byteArray1, byte[] byteArray2) {
      for (int i = 0; i < byteArray1.length; i++) {
         if (byteArray1[i] < byteArray2[i]) {
            return -1;
         }

         if (byteArray1[i] > byteArray2[i]) {
            return 1;
         }
      }

      return 0;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public int compare(Object var1, Object var2) {
      return this.compare((byte[])var1, (byte[])var2);
   }
}
