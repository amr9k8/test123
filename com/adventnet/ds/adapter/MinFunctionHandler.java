package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import java.util.List;

public class MinFunctionHandler extends AbstractFunctionHandler {
   @Override
   public void processNextRow(List rows, List dataList) {
      int[] indexes = this.getMinIndexes();
      int selectSize = this.actualSQ.getSelectColumns().size();
      int size = rows.size();

      for (int i = 0; i < size; i++) {
         List currRow = (List)rows.get(i);
         int currIndex = 0;

         for (int j = 0; j < selectSize; j++) {
            Object value = currRow.get(j);
            if (j == indexes[currIndex]) {
               currIndex++;
               if (i == 0) {
                  dataList.set(j, value);
               } else {
                  int compared = ((Comparable)dataList.get(j)).compareTo((Comparable)value);
                  if (compared == 0) {
                     dataList.set(j, value);
                  } else if (compared < 0) {
                     dataList.set(j, dataList.get(j));
                  } else if (compared > 0) {
                     dataList.set(j, value);
                  }
               }
            } else if (i == 0 && dataList.get(j) instanceof Column) {
               dataList.set(j, value);
            }
         }
      }
   }

   private int[] getMinIndexes() {
      List selectCols = this.actualSQ.getSelectColumns();
      int selSize = selectCols.size();
      int[] indexes = new int[selSize];
      int currIndex = 0;

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null && col.getFunction() == 3) {
            indexes[currIndex] = i;
            currIndex++;
         }
      }

      return indexes;
   }
}
