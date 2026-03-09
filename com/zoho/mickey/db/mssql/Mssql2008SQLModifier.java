package com.zoho.mickey.db.mssql;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.db.AbstractSQLModifier;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class Mssql2008SQLModifier extends AbstractSQLModifier {
   private static final Logger LOGGER = Logger.getLogger(Mssql2008SQLModifier.class.getName());

   @Override
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      String sqlToReturn = sql;
      if (range != null) {
         StringBuilder sb = new StringBuilder();
         boolean isDistinctUsed = true;
         int numberOfRows = range.getNumberOfObjects();
         String selString = "SELECT DISTINCT";
         String queryString = sql.toUpperCase(Locale.ENGLISH);
         int selectIndex = queryString.startsWith(selString) ? queryString.indexOf(selString) : -1;
         if (selectIndex < 0) {
            selString = "SELECT";
            selectIndex = queryString.indexOf(selString);
            isDistinctUsed = false;
         }

         String ORDER_BY = "order by";
         int startIndex = range.getStartIndex();
         numberOfRows = numberOfRows < 0 ? 0 : numberOfRows;
         startIndex = startIndex < 1 ? 0 : startIndex;
         if (Boolean.valueOf(PersistenceInitializer.getConfigurationValue("use_top_for_range"))) {
            LOGGER.warning(
               "The TOP Query used for Range is deprecated.It will be removed in future milestones.Kindly avoid using the configuration 'use_top_for_range'. "
            );
            if (numberOfRows > 0) {
               LOGGER.warning(
                  " TOP clause is being used to form range query in MSSQL Kindly use proper column alias if the same column name from different tables are added in select query."
               );
               String rangeSql = " TOP " + (startIndex + numberOfRows) + " ";
               sb.append(selString + rangeSql);
               sb.append(sql.substring(selectIndex + selString.length()));
               sqlToReturn = sb.toString();
            }
         } else {
            int index = sql.toLowerCase(Locale.ENGLISH).lastIndexOf(ORDER_BY);
            if (index <= 0) {
               throw new QueryConstructionException("Cannot construct range query without 'ORDER BY' clause");
            }

            LOGGER.log(Level.FINER, "query before modification ::{0}", sql);
            String orderByCols = sql.substring(index + ORDER_BY.length());
            orderByCols = orderByCols.trim();
            sql = sql.substring(0, index);
            String origsql = sql.substring(selectIndex + selString.length());
            int fromIdx = this.getIndexAfterFrom(origsql);
            String orderByClause = this.getOrderByClause(origsql.substring(0, fromIdx), orderByCols, isDistinctUsed, false);
            StringBuilder row_number = new StringBuilder();
            row_number.append(", ROW_NUMBER() OVER ( ").append(orderByClause).append(" ) AS ROW_NUM ");
            StringBuilder rangeSql = new StringBuilder(" ORG_QUERY.ROW_NUM BETWEEN ");
            rangeSql.append(startIndex);
            rangeSql.append(" AND ");
            if (numberOfRows > 0) {
               rangeSql.append(startIndex < 1 ? numberOfRows : startIndex - 1 + numberOfRows);
            } else {
               rangeSql.append(Long.MAX_VALUE);
            }

            sb = new StringBuilder();
            if (isDistinctUsed) {
               sb.append("SELECT * FROM (");
               sb.append("SELECT *");
               sb.append((CharSequence)row_number);
               sb.append(" from (");
               sb.append(selString);
               sb.append(" ");
               sb.append(origsql);
               sb.append(") AS  INNER_QUERY ");
               sb.append(") AS ORG_QUERY ");
               sb.append("WHERE ");
               sb.append((CharSequence)rangeSql);
            } else {
               sb.append("SELECT * FROM (");
               sb.append(selString);
               sb.append(" ");
               sb.append(origsql.substring(0, fromIdx));
               sb.append((CharSequence)row_number);
               sb.append(origsql.substring(fromIdx));
               sb.append(") AS  ORG_QUERY ");
               sb.append("WHERE ");
               sb.append((CharSequence)rangeSql);
            }

            sqlToReturn = sb.toString();
         }
      }

      LOGGER.log(Level.FINER, " Final SQL {0}", sqlToReturn);
      return sqlToReturn;
   }

   private int getIndexAfterFrom(String origsql) {
      String select_sql = origsql.toLowerCase(Locale.ENGLISH);
      int openBraceIdx = select_sql.indexOf("(");
      int fromIdx = this.getMatchingPatternStartIndex(select_sql, " from+\\(| from |\"from ");
      int closeBraceIdx = 0;
      if (openBraceIdx != -1 && fromIdx > openBraceIdx && !select_sql.trim().startsWith("*")) {
         while (select_sql.indexOf("(", closeBraceIdx) != -1) {
            openBraceIdx = select_sql.indexOf("(", closeBraceIdx);
            int fromIdxNew = this.getMatchingPatternStartIndex(select_sql.substring(closeBraceIdx, openBraceIdx), " from+\\(| from |\"from ");
            if (fromIdxNew != -1) {
               break;
            }

            closeBraceIdx = this.getClosingBrace(select_sql, openBraceIdx);
         }
      }

      int fromIdxNew = this.getMatchingPatternStartIndex(select_sql.substring(closeBraceIdx), " from+\\(| from |\"from ");
      if (fromIdxNew != -1) {
         fromIdx = closeBraceIdx + fromIdxNew + 1;
      }

      return fromIdx;
   }

   private int getMatchingPatternStartIndex(String sql, String regex) {
      Pattern pattern = Pattern.compile(regex);
      Matcher matcher = pattern.matcher(sql);
      return matcher.find() ? matcher.start() : -1;
   }

   private int getClosingBrace(String sql, int openBraceIdx) {
      int braceCnt = 1;

      for (int idx = openBraceIdx + 1; idx < sql.length(); idx++) {
         char charAtIdx = sql.charAt(idx);
         if (charAtIdx == '(') {
            braceCnt++;
         }

         if (charAtIdx == ')') {
            if (--braceCnt == 0) {
               return idx;
            }
         }
      }

      return -1;
   }

   private String getOrderByClause(String select_sql, String orderByCols, boolean isDistinctUsed, boolean isUnion) {
      if (select_sql.trim().startsWith("*")) {
         return " ORDER BY " + orderByCols;
      } else {
         String[] sortColumns = orderByCols.split(",");
         String[] columns = new String[sortColumns.length];
         String[] order = new String[sortColumns.length];
         int j = 0;

         for (String sortCol : sortColumns) {
            sortCol = sortCol.trim();
            String[] colOrder = sortCol.trim().split(" ");
            columns[j] = colOrder[0];
            order[j] = colOrder.length > 1 ? colOrder[colOrder.length - 1] : "ASC";
            if (sortCol.contains("(")) {
               int colEndIdx = this.getClosingBrace(sortCol, sortCol.indexOf("("));
               columns[j] = sortCol.substring(0, colEndIdx + 1);
               order[j] = sortCol.length() - 1 <= colEndIdx ? "ASC" : sortCol.substring(colEndIdx + 1);
            }

            j++;
         }

         Map<Object, String> colNameMap = new HashMap<>();
         int openBraceIdx = 1;
         int closeIdx = 0;

         for (int colIdx = 0; select_sql.indexOf("(", openBraceIdx) != -1; colIdx++) {
            openBraceIdx = select_sql.indexOf("(", openBraceIdx);
            closeIdx = this.getClosingBrace(select_sql, openBraceIdx);
            int startIndex = select_sql.lastIndexOf(",", openBraceIdx);
            startIndex = startIndex > 0 ? startIndex : 0;
            int nextFnIdx = select_sql.indexOf("(", closeIdx);
            if (nextFnIdx != -1) {
               while (nextFnIdx != -1 && select_sql.substring(closeIdx, nextFnIdx).indexOf(",") == -1) {
                  closeIdx = this.getClosingBrace(select_sql, nextFnIdx);
                  nextFnIdx = select_sql.indexOf("(", closeIdx);
               }
            }

            int endIndex = select_sql.indexOf(",", closeIdx);
            endIndex = endIndex > 0 ? endIndex : select_sql.length();
            String column = select_sql.substring(startIndex + 1, endIndex);
            colNameMap.put("column" + colIdx, column);
            select_sql = select_sql.substring(0, startIndex + 1) + "column" + colIdx + select_sql.substring(endIndex);
         }

         StringBuilder orderByString = new StringBuilder(" ORDER BY ");
         LOGGER.log(Level.FINER, "Query after Regex ::{0}", select_sql);
         String[] selectColumns = select_sql.split(",");
         Map<String, String> ColumnAliasVsName = new HashMap<>();

         for (int idx = 0; idx < selectColumns.length; idx++) {
            String columnName = selectColumns[idx].trim();
            columnName = colNameMap.get(columnName) != null ? colNameMap.get(columnName) : columnName;
            String[] columnNameAndAlias = columnName.trim().split(" ");
            if (columnNameAndAlias.length > 1) {
               ColumnAliasVsName.put(columnNameAndAlias[columnNameAndAlias.length - 1], columnNameAndAlias[0]);
            }
         }

         int cnt = 0;

         for (String column : columns) {
            String sortCol = "";
            if (cnt != 0) {
               orderByString.append(", ");
            }

            try {
               int ind = Integer.parseInt(column) - 1;
               sortCol = selectColumns[ind];
            } catch (NumberFormatException var27) {
               sortCol = column;
            }

            sortCol = sortCol.trim();
            if (isDistinctUsed) {
               String[] sortColumn = sortCol.split(" ");
               String sort_column = sortColumn[sortColumn.length - 1];
               if (colNameMap.get(String.valueOf(sort_column)) != null) {
                  sort_column = colNameMap.get(String.valueOf(sort_column));
               }

               int aliasIndex = sort_column.toLowerCase(Locale.ENGLISH).lastIndexOf(" as ");
               if (sort_column.split(" ").length > 1) {
                  sort_column = aliasIndex != -1 ? sort_column.substring(aliasIndex + 3) : sort_column.substring(sort_column.lastIndexOf(" "));
               }

               String[] temp = sort_column.split("\"\\.");
               if (temp.length > 1) {
                  sortCol = temp[temp.length - 1];
                  sortCol = sortCol.trim().endsWith(")") ? sortCol.substring(0, sortCol.length() - 1) : sortCol;
               } else {
                  sortCol = sort_column;
               }
            } else {
               StringTokenizer st = new StringTokenizer(sortCol, " ", false);
               if (st.hasMoreTokens()) {
                  String sort_columnx = st.nextToken();
                  if (colNameMap.get(String.valueOf(sort_columnx)) != null) {
                     sort_columnx = colNameMap.get(String.valueOf(sort_columnx));
                     int aliasIndexx = sort_columnx.toLowerCase(Locale.ENGLISH).lastIndexOf(" as ");
                     sortCol = aliasIndexx != -1 ? sort_columnx.substring(0, aliasIndexx) : sort_columnx.substring(0, sort_columnx.lastIndexOf(" "));
                  } else if (!isUnion) {
                     sortCol = ColumnAliasVsName.get(sort_columnx) != null ? ColumnAliasVsName.get(sort_columnx) : sort_columnx;
                  } else {
                     Map<String, String> columnNameVsAlias = new HashMap<>();

                     for (Entry<String, String> entry : ColumnAliasVsName.entrySet()) {
                        columnNameVsAlias.put(entry.getValue(), entry.getKey());
                     }

                     if (columnNameVsAlias.get(sort_columnx) != null) {
                        sortCol = columnNameVsAlias.get(sort_columnx);
                     } else {
                        int column_idx = sort_columnx.indexOf(".");
                        if (column_idx > 0) {
                           sortCol = sort_columnx.substring(column_idx + 1);
                        } else {
                           sortCol = sort_columnx;
                        }
                     }
                  }
               }
            }

            orderByString.append(sortCol).append(" ").append(order[cnt]);
            cnt++;
         }

         LOGGER.log(Level.FINE, "orderByString {0}", orderByString);
         return orderByString.toString();
      }
   }

   @Override
   public String getSQLForUnionWithRange(String unionSQL, Range range) throws QueryConstructionException {
      LOGGER.log(Level.FINE, "plain unionsql string : {0}", unionSQL);
      String ORDER_BY = "order by";
      StringBuilder sb = new StringBuilder();
      sb.append("SELECT * FROM (");
      sb.append("SELECT * ");
      String row_number = ", ROW_NUMBER() OVER ( ";
      int index = unionSQL.toLowerCase(Locale.ENGLISH).lastIndexOf(ORDER_BY);
      String orderByCols = unionSQL.substring(index + ORDER_BY.length());
      orderByCols = orderByCols.trim();
      unionSQL = unionSQL.substring(0, index);
      int union_index = unionSQL.toLowerCase(Locale.ENGLISH).indexOf("union");
      String leftQueryString = unionSQL.substring(0, union_index);
      String select = "(SELECT";
      String select1 = "(SELECT * FROM (SELECT";
      String compare_query = leftQueryString.substring(0, select1.length());
      boolean append_query = false;
      if (compare_query.equals(select1)) {
         append_query = true;
      } else {
         append_query = false;
      }

      int lastClosingIndex = leftQueryString.lastIndexOf(")") - 1;
      leftQueryString = append_query
         ? leftQueryString.substring(select1.length(), leftQueryString.lastIndexOf(")", lastClosingIndex))
         : leftQueryString.substring(select.length(), leftQueryString.lastIndexOf(")"));
      index = this.getIndexAfterFrom(leftQueryString);
      leftQueryString = leftQueryString.substring(0, index);
      orderByCols = this.getOrderByClause(leftQueryString, orderByCols, false, true);
      if (orderByCols != null) {
         row_number = row_number + orderByCols;
      }

      LOGGER.log(Level.FINE, "added orderby in unionsql string : {0}", row_number);
      row_number = row_number + " ) AS NEW_ROW_NUM FROM ( ";
      sb.append(row_number);
      sb.append(unionSQL);
      sb.append(") NEW_ROW ");
      sb.append(") AS  ORG_QUERY ");
      if (range != null) {
         sb.append("WHERE ");
         int numberOfRows = range.getNumberOfObjects();
         int startIndex = range.getStartIndex();
         numberOfRows = numberOfRows < 0 ? 0 : numberOfRows;
         startIndex = startIndex < 1 ? 0 : startIndex;
         StringBuilder rangeSql = new StringBuilder(" ORG_QUERY.NEW_ROW_NUM BETWEEN ");
         rangeSql.append(startIndex);
         rangeSql.append(" AND ");
         if (numberOfRows > 0) {
            rangeSql.append(startIndex < 1 ? numberOfRows : startIndex - 1 + numberOfRows);
         } else {
            rangeSql.append(Long.MAX_VALUE);
         }

         sb.append((CharSequence)rangeSql);
      }

      LOGGER.log(Level.FINE, "unionQuery : {0}", sb.toString());
      return sb.toString();
   }
}
