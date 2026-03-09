package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import java.util.List;

public class CountFunctionHandler extends AbstractFunctionHandler {
   @Override
   public void processNextRow(List rows, List dataList) {
      int[] indexes = this.getCountIndexes();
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
                  dataList.set(j, new Integer((Integer)dataList.get(j) + (Integer)value));
               }
            } else if (i == 0) {
               dataList.set(j, value);
            }
         }
      }
   }

   private int[] getCountIndexes() {
      List selectCols = this.actualSQ.getSelectColumns();
      int selSize = selectCols.size();
      int[] indexes = new int[selSize];
      int currIndex = 0;

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null && col.getFunction() == 2) {
            indexes[currIndex] = i;
            currIndex++;
         }
      }

      return indexes;
   }
}
