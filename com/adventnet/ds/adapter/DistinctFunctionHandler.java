package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import java.util.List;

public class DistinctFunctionHandler extends AbstractFunctionHandler {
   @Override
   public void init(SelectQuery actualSQ, SelectQuery sqForDataRetrieval) throws DataSourceException {
      super.init(actualSQ, sqForDataRetrieval);
      List selectCols = sqForDataRetrieval.getSelectColumns();
      int selSize = selectCols.size();
      if (selSize != 1) {
         throw new DataSourceException(
            "When distinct is selected, there should be only one column selected, either DISTINCT(<col_name>) or COUNT(DISTINCT(<col_name>))"
         );
      } else {
         Column col = (Column)selectCols.get(0);
         if (col.getFunction() == 2 && col.getColumn().getFunction() == 1) {
            throw new DataSourceException("COUNT(DISTINCT) is not supported as of now");
         } else {
            if (col.getFunction() == 1) {
               boolean exist = this.doesColExistInSort(col.getColumn(), sqForDataRetrieval.getSortColumns());
               if (!exist) {
                  sqForDataRetrieval.addSortColumn(new SortColumn(col.getColumn(), true));
               }
            }
         }
      }
   }

   private boolean doesColExistInSort(Column col, List sortCols) {
      int sortSize = sortCols.size();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sort = (SortColumn)sortCols.get(i);
         if (sort.getColumn().equals(col)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public void processNextRow(List rows, List dataList) {
      List list = (List)rows.get(0);
      int size = list.size();

      for (int i = 0; i < size; i++) {
         dataList.set(i, list.get(i));
      }
   }
}
