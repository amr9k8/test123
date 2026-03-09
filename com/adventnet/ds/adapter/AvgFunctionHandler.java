package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import java.util.ArrayList;
import java.util.List;

public class AvgFunctionHandler extends AbstractFunctionHandler {
   @Override
   public void init(SelectQuery actualSQ, SelectQuery sqForDataRetrieval) throws DataSourceException {
      super.init(actualSQ, sqForDataRetrieval);
      this.doPreProcessing();
   }

   private void doPreProcessing() {
      List actual = this.actualSQ.getSelectColumns();
      List retrieved = this.sqForDataRetrieval.getSelectColumns();
      int retSize = retrieved.size();

      for (int i = 0; i < retSize; i++) {
         Column col = (Column)retrieved.get(i);
         if (col.getColumn() != null && col.getFunction() == 6) {
            Column countCol = col.getColumn();
            boolean countExist = this.doesCountExist(countCol, retrieved);
            if (!countExist) {
               this.sqForDataRetrieval.addSelectColumn(countCol.count());
            }
         }
      }
   }

   private boolean doesCountExist(Column col, List retrieved) {
      int retSize = retrieved.size();

      for (int i = 0; i < retSize; i++) {
         Column retCol = (Column)retrieved.get(i);
         if (retCol.getColumn().equals(col) && retCol.getFunction() == 2) {
            return true;
         }
      }

      return false;
   }

   @Override
   public void processNextRow(List rows, List dataList) {
      int[] indexes = this.getAvgIndexes();
      int indxLength = indexes.length;
      List avgVals = new ArrayList(indxLength);
      List countVals = new ArrayList(indxLength);

      for (int i = 0; i < indxLength; i++) {
         countVals.add(null);
         avgVals.add(null);
      }

      int[] countIndexes = this.getCountIndexes(indexes);
      int selectSize = this.actualSQ.getSelectColumns().size();
      int dataRetSize = this.sqForDataRetrieval.getSelectColumns().size();
      int size = rows.size();

      for (int i = 0; i < size; i++) {
         List currRow = (List)rows.get(i);
         int currIndex = 0;

         for (int j = 0; j < selectSize; j++) {
            Object value = currRow.get(j);
            if (currIndex < indexes.length && j == indexes[currIndex]) {
               Object count = currRow.get(countIndexes[currIndex]);
               if (countVals.size() != 0 && countVals.get(currIndex) != null) {
                  if (count instanceof Integer) {
                     countVals.set(currIndex, new Integer((Integer)countVals.get(currIndex) + (Integer)count));
                  } else if (count instanceof Double) {
                     countVals.set(currIndex, new Double((Double)countVals.get(currIndex) + (Double)count));
                  } else if (count instanceof Float) {
                     countVals.set(currIndex, new Float((Float)countVals.get(currIndex) + (Float)count));
                  } else if (count instanceof Long) {
                     countVals.set(currIndex, new Long((Long)countVals.get(currIndex) + (Long)count));
                  }
               } else if (count instanceof Integer) {
                  countVals.set(currIndex, (Integer)count);
               } else if (count instanceof Double) {
                  countVals.set(currIndex, (Double)count);
               } else if (count instanceof Float) {
                  countVals.set(currIndex, (Float)count);
               } else if (count instanceof Long) {
                  countVals.set(currIndex, (Long)count);
               }

               if (avgVals.get(currIndex) == null) {
                  if (value instanceof Integer) {
                     avgVals.set(currIndex, new Integer((Integer)value * (Integer)count));
                  } else if (value instanceof Double) {
                     if (count instanceof Integer) {
                        avgVals.set(currIndex, new Double((Double)value * ((Integer)count).intValue()));
                     } else {
                        avgVals.set(currIndex, new Double((Double)value * (Double)count));
                     }
                  } else if (value instanceof Long) {
                     if (count instanceof Integer) {
                        avgVals.set(currIndex, new Long((Long)value * ((Integer)count).intValue()));
                     } else {
                        avgVals.set(currIndex, new Long((Long)value * (Long)count));
                     }
                  } else if (value instanceof Float) {
                     if (count instanceof Integer) {
                        avgVals.set(currIndex, new Float((Float)value * ((Integer)count).intValue()));
                     } else {
                        avgVals.set(currIndex, new Float((Float)value * (Float)count));
                     }
                  }
               } else if (value instanceof Integer) {
                  avgVals.set(currIndex, new Integer((Integer)avgVals.get(currIndex) + (Integer)value * (Integer)count));
               } else if (value instanceof Double) {
                  if (count instanceof Integer) {
                     avgVals.set(currIndex, new Double((Double)avgVals.get(currIndex) + (Double)value * ((Integer)count).intValue()));
                  } else {
                     avgVals.set(currIndex, new Double((Double)avgVals.get(currIndex) + (Double)value * (Double)count));
                  }
               } else if (value instanceof Long) {
                  if (count instanceof Integer) {
                     avgVals.set(currIndex, new Long((Long)avgVals.get(currIndex) + (Long)value * ((Integer)count).intValue()));
                  } else {
                     avgVals.set(currIndex, new Long((Long)avgVals.get(currIndex) + (Long)value * (Long)count));
                  }
               } else if (value instanceof Float) {
                  if (count instanceof Integer) {
                     avgVals.set(currIndex, new Float((Float)avgVals.get(currIndex) + (Float)value * ((Integer)count).intValue()));
                  } else {
                     avgVals.set(currIndex, new Float((Float)avgVals.get(currIndex) + (Float)value * (Float)count));
                  }
               }

               currIndex++;
            } else if (i == 0 && dataList.get(j) instanceof Column) {
               dataList.set(j, value);
            }
         }
      }

      int indexesLength = indexes.length;

      for (int i = 0; i < indexesLength; i++) {
         Object avgVal = avgVals.get(i);
         Object countVal = countVals.get(i);
         if (avgVal instanceof Integer) {
            dataList.set(indexes[i], new Integer((Integer)avgVal / (Integer)countVal));
         } else if (avgVal instanceof Long) {
            if (countVal instanceof Integer) {
               dataList.set(indexes[i], new Long((Long)avgVal / ((Integer)countVal).intValue()));
            } else {
               dataList.set(indexes[i], new Long((Long)avgVal / (Long)countVal));
            }
         } else if (avgVal instanceof Double) {
            if (countVal instanceof Integer) {
               dataList.set(indexes[i], new Double((Double)avgVal / ((Integer)countVal).intValue()));
            } else {
               dataList.set(indexes[i], new Double((Double)avgVal / (Double)countVal));
            }
         } else if (avgVal instanceof Float) {
            if (countVal instanceof Integer) {
               dataList.set(indexes[i], new Float((Float)avgVal / ((Integer)countVal).intValue()));
            } else {
               dataList.set(indexes[i], new Float((Float)avgVal / (Float)countVal));
            }
         }
      }
   }

   private int[] getAvgIndexes() {
      List selectCols = this.actualSQ.getSelectColumns();
      int selSize = selectCols.size();
      int[] indexes = new int[selSize];
      int currIndex = 0;

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null && col.getFunction() == 6) {
            indexes[currIndex] = i;
            currIndex++;
         }
      }

      return indexes;
   }

   private int[] getCountIndexes(int[] avgIndexes) {
      int[] countIndexes = new int[avgIndexes.length];
      List selCols = this.sqForDataRetrieval.getSelectColumns();
      List actualCols = this.actualSQ.getSelectColumns();
      int selSize = selCols.size();

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selCols.get(i);
         if (col.getColumn() != null && col.getFunction() == 2) {
            Column column = col.getColumn();
            int avgLength = avgIndexes.length;

            for (int j = 0; j < avgLength; j++) {
               Column retCol = (Column)actualCols.get(avgIndexes[j]);
               if (retCol.equals(column)) {
                  countIndexes[j] = i;
               }
            }
         }
      }

      return countIndexes;
   }
}
