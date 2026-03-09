package com.adventnet.ds.query;

import java.util.Comparator;
import java.util.List;
import java.util.Vector;

class RowComparator implements Comparator {
   int sortSize = 0;
   private List sortColumns = null;
   private Vector orderVect = new Vector();
   int[] order = null;

   RowComparator(List sortColumns, Vector orderVect, int[] order) {
      this.sortColumns = sortColumns;
      this.orderVect = orderVect;
      this.order = order;
      if (sortColumns != null) {
         this.sortSize = sortColumns.size();
      }
   }

   @Override
   public int compare(Object vectObj1, Object vectObj2) {
      int retVal = 0;
      Vector vect1 = (Vector)vectObj1;
      Vector vect2 = (Vector)vectObj2;

      for (int i = 0; i < this.sortSize; i++) {
         Object obj1 = vect1.get(this.order[i] - 1);
         Object obj2 = vect2.get(this.order[i] - 1);
         boolean isAscending = ((SortColumn)this.sortColumns.get(i)).isAscending();
         retVal = this.getComparedValue(obj1, obj2, (Vector)this.orderVect.get(i), isAscending);
         if (retVal != 0) {
            return retVal;
         }
      }

      return retVal;
   }

   private int getComparedValue(Object obj1, Object obj2, Vector vect, boolean isAscending) {
      if (vect == null) {
         if (obj1 instanceof String) {
            return this.getValue(DataSet.coll.compare(obj1, obj2), isAscending);
         } else {
            return obj1 instanceof Boolean
               ? this.getComparedValue(String.valueOf(obj1), String.valueOf(obj2), isAscending)
               : this.getComparedValue(obj1, obj2, isAscending);
         }
      } else {
         int firstInd = vect.indexOf(obj1);
         int secInd = vect.indexOf(obj2);
         if (firstInd == secInd) {
            return 0;
         } else {
            return firstInd > secInd ? 1 : -1;
         }
      }
   }

   private int getComparedValue(Object obj1, Object obj2, boolean isAscending) {
      if (obj1 == obj2) {
         return 0;
      } else if (obj1 == null) {
         return this.getValue(-1, isAscending);
      } else {
         return obj2 == null ? this.getValue(1, isAscending) : this.getValue(((Comparable)obj1).compareTo(obj2), isAscending);
      }
   }

   private int getValue(int ret, boolean isAscending) {
      return isAscending ? ret : -ret;
   }
}
