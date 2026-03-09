package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import java.util.List;

public class SumFunctionHandler extends AbstractFunctionHandler {
   @Override
   public void processNextRow(List rows, List dataList) {
      int[] indexes = this.getSumIndexes();
      int selectSize = this.actualSQ.getSelectColumns().size();
      int size = rows.size();

      for (int i = 0; i < size; i++) {
         List currRow = (List)rows.get(i);
         int currIndex = 0;

         for (int j = 0; j < selectSize; j++) {
            Object value = currRow.get(j);
            if (j == indexes[currIndex]) {
               if (i == 0) {
                  dataList.set(j, value);
               } else {
                  Object value1 = dataList.get(j);
                  if (value1 instanceof Integer) {
                     dataList.set(j, new Integer((Integer)value1 + (Integer)value));
                  } else if (value1 instanceof Double) {
                     dataList.set(j, new Double((Double)value1 + (Double)value));
                  } else if (value1 instanceof Float) {
                     dataList.set(j, new Float((Float)value1 + (Float)value));
                  } else if (value1 instanceof Long) {
                     dataList.set(j, new Long((Long)value1 + (Long)value));
                  }
               }
            } else if (i == 0) {
               dataList.set(j, value);
            }
         }
      }
   }

   private int[] getSumIndexes() {
      List selectCols = this.actualSQ.getSelectColumns();
      int selSize = selectCols.size();
      int[] indexes = new int[selSize];
      int currIndex = 0;

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null && col.getFunction() == 5) {
            indexes[currIndex] = i;
            currIndex++;
         }
      }

      return indexes;
   }
}
