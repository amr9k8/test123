package com.adventnet.db.util;

import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.ds.query.util.SASCachePlugin;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.cache.CacheManager;
import com.zoho.mickey.api.SQLStringAPI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SelectQueryStringUtil {
   private static Pattern varPat = Pattern.compile("\\$\\s*\\{([^\\}]*)\\s*\\}");
   private static String templateRegex = "\\{[^{}]+\\}";
   private static SASCachePlugin cache = SASCachePlugin.getSASCachePluginImpl();
   private static final Logger LOGGER = Logger.getLogger(SelectQueryImpl.class.getName());

   public static boolean containsKey(String queryKey) {
      Map temp = getTableFromCache("SelectSQLString", 2, 3);
      return temp == null ? false : temp.containsKey(queryKey);
   }

   public static String getSQLString(String queryKey) {
      Map temp = getTableFromCache("SelectSQLString", 2, 3);
      if (temp == null) {
         return null;
      } else {
         String sql = (String)temp.get(queryKey);
         if (sql != null) {
            return sql;
         } else {
            sql = getQueryFromDB(queryKey);
            if (sql != null) {
               temp.put(queryKey, sql);
            }

            return sql;
         }
      }
   }

   private static String getQueryFromDB(String queryKey) {
      String sql = null;
      Connection conn = null;
      PreparedStatement pstmt = null;
      ResultSet rs = null;

      Object var6;
      try {
         conn = RelationalAPI.getInstance().getConnection();
         pstmt = conn.prepareStatement("SELECT SELECT_SQL from SelectSQLString where QUERY_KEY = ?");
         pstmt.setString(1, queryKey);
         rs = pstmt.executeQuery();
         if (rs.next()) {
            sql = rs.getString(1);
         }

         return sql;
      } catch (Exception var24) {
         var6 = null;
      } finally {
         try {
            if (rs != null) {
               rs.close();
            }
         } catch (Exception var23) {
            var23.printStackTrace();
         }

         try {
            if (pstmt != null) {
               pstmt.close();
            }
         } catch (Exception var22) {
            var22.printStackTrace();
         }

         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var21) {
            LOGGER.log(Level.INFO, "Exception occurred while closing db resources - {0}", (Throwable)var21);
         }
      }

      return (String)var6;
   }

   public static String[] getTemplatesForKey(String queryKey) {
      Object[] arr = getParsedinfo(queryKey);
      return arr == null ? null : (String[])arr[1];
   }

   public boolean isTemplatesPresent(String sqlString) {
      return sqlString == null ? false : sqlString.matches(varPat.pattern());
   }

   public static String replaceAllTemplatesForKey(String key) throws QueryConstructionException {
      Object[] arr = getParsedinfo(key);
      if (arr == null) {
         throw new QueryConstructionException("No SelectQuery defined for this key " + key + " in SelectSQLString Table");
      } else {
         return replaceTemplates((String[])arr[0], (String[])arr[1], (boolean[])arr[2], null);
      }
   }

   public static String replaceAllTemplatesForSQL(String sqlString, Map templateValues) throws QueryConstructionException {
      Object[] arr = getParsedinfoForSQL(sqlString);
      return replaceTemplates((String[])arr[0], (String[])arr[1], (boolean[])arr[2], templateValues);
   }

   public static String replaceAllTemplatesForKey(String key, Object[] templateValues) throws QueryConstructionException {
      Object[] arr = getParsedinfo(key);
      if (arr == null) {
         throw new QueryConstructionException("No SelectQuery defined for this key " + key + " in SelectSQLString Table");
      } else {
         String[] templates = (String[])arr[1];
         boolean[] isSysHandler = (boolean[])arr[2];
         HashMap map = new HashMap(templates.length);
         int j = 0;

         for (int i = 0; i < templates.length; i++) {
            if (!isSysHandler[i]) {
               try {
                  map.put(templates[i], templateValues[j++]);
               } catch (ArrayIndexOutOfBoundsException var9) {
                  throw new QueryConstructionException(
                     "Either templateValues[] array is not specified properly OR System templates are not properly defined in SystemTemplateHandler table for the queryKey "
                        + key
                  );
               }
            }
         }

         return replaceTemplates((String[])arr[0], templates, isSysHandler, map);
      }
   }

   public static String replaceAllTemplatesForKey(String key, Map templateValues) throws QueryConstructionException {
      Object[] arr = getParsedinfo(key);
      if (arr == null) {
         throw new QueryConstructionException("No SelectQuery defined for this key " + key + " in SelectSQLString Table");
      } else {
         return replaceTemplates((String[])arr[0], (String[])arr[1], (boolean[])arr[2], templateValues);
      }
   }

   private static Map getTableFromCache(String tableName, int keyIndex, int valueIndex) {
      Map handlerMap = null;

      try {
         if (PersistenceInitializer.onSAS()) {
            handlerMap = (Map)cache.get(tableName);
         } else {
            handlerMap = CacheManager.getCacheRepository() != null ? (Map)CacheManager.getCacheRepository().getFromCache(tableName) : null;
         }

         if (handlerMap != null) {
            return handlerMap;
         } else {
            try {
               handlerMap = new HashMap();
               Persistence persistence = (Persistence)BeanUtil.lookup("Persistence");
               DataObject dobj = persistence.get(tableName, (Criteria)null);
               Iterator ite = dobj.getRows(tableName);

               while (ite.hasNext()) {
                  Row temp = (Row)ite.next();
                  String key = (String)temp.get(keyIndex);
                  String value = (String)temp.get(valueIndex);
                  if (key != null || value != null) {
                     handlerMap.put(key, value);
                  }
               }
            } catch (Exception var10) {
               return null;
            }

            if (PersistenceInitializer.onSAS()) {
               cache.put(tableName, handlerMap);
            } else if (CacheManager.getCacheRepository() != null) {
               CacheManager.getCacheRepository().addToCache(tableName, handlerMap);
            }

            return handlerMap;
         }
      } catch (Exception var11) {
         return null;
      }
   }

   private static Object[] getParsedinfo(String queryKey) {
      try {
         if (queryKey == null) {
            return null;
         } else {
            String key = "SelectSQLString:" + queryKey.trim();
            Object[] parsedInfo = null;
            if (PersistenceInitializer.onSAS()) {
               parsedInfo = (Object[])cache.get(key);
            } else {
               parsedInfo = CacheManager.getCacheRepository() != null ? (Object[])CacheManager.getCacheRepository().getFromCache(key) : null;
            }

            if (parsedInfo != null) {
               return parsedInfo;
            } else {
               String sql = getSQLString(queryKey);
               if (sql == null) {
                  return null;
               } else {
                  parsedInfo = getParsedinfoForSQL(sql);
                  if (PersistenceInitializer.onSAS()) {
                     cache.put(key, parsedInfo);
                  } else if (CacheManager.getCacheRepository() != null) {
                     CacheManager.getCacheRepository().addToCache(key, parsedInfo);
                  }

                  return parsedInfo;
               }
            }
         }
      } catch (Exception var4) {
         throw new RuntimeException(var4);
      }
   }

   private static Object[] getParsedinfoForSQL(String sql) throws QueryConstructionException {
      validateSQL(sql);
      String[] staticList = varPat.split(sql);
      List variables = new ArrayList(staticList.length);
      Matcher mat = varPat.matcher(sql);

      while (mat.find()) {
         variables.add(mat.group(1).intern().trim());
      }

      int size = variables.size();
      boolean[] isSystemHandler = new boolean[size];

      for (int i = 0; i < size; i++) {
         if (isSystemTemplate((String)variables.get(i))) {
            isSystemHandler[i] = true;
         } else {
            isSystemHandler[i] = false;
         }
      }

      return new Object[]{staticList, variables.toArray(new String[variables.size()]), isSystemHandler};
   }

   private static void validateSQL(String sql) throws QueryConstructionException {
      if (sql.contains("${") && sql.contains("}")) {
         String templateSql = sql.replaceAll(templateRegex, "");
         if (templateSql.contains("}")) {
            throw new QueryConstructionException("Improper template found");
         }
      }
   }

   private static String getValueFromHandler(String template, Map templateValues) {
      String value = null;
      String key = template;
      SelectQueryStringUtil.SelectQueryTemplateHandler sysHandler = null;
      int index = template.indexOf(58);
      if (index > -1) {
         key = template.substring(0, index).trim();
         if (templateValues == null) {
            templateValues = new HashMap(1);
         }

         templateValues.put(key, template.substring(index + 1).trim());
      }

      try {
         String className = getSystemHandlerClassName(key);
         if ("NULL".equalsIgnoreCase(className)) {
            value = "";
         } else {
            sysHandler = (SelectQueryStringUtil.SelectQueryTemplateHandler)Class.forName(className).newInstance();
            value = sysHandler.getTemplateValue(key, templateValues);
         }

         return value;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting value from handler", (Throwable)var7);
         return null;
      }
   }

   private static SQLGenerator getSQLGenerator() throws QueryConstructionException {
      return RelationalAPI.getInstance().getDBAdapter().getSQLGenerator();
   }

   private static void fillColumnName(Criteria cr) {
      if (cr != null) {
         fillColumnName(cr.getLeftCriteria());
         fillColumnName(cr.getRightCriteria());
         Column column = cr.getColumn();
         if (column != null && column.getColumnName() == null) {
            QueryUtil.setType(column.getTableAlias(), column);
         }
      }
   }

   private static String getValueFromObject(Object temp) throws QueryConstructionException {
      String value = null;
      if (temp instanceof Criteria) {
         fillColumnName((Criteria)temp);
         value = getSQLGenerator().formWhereClause((Criteria)temp);
      } else if (temp instanceof Join) {
         ArrayList joins = new ArrayList(1);
         joins.add(temp);
         value = getSQLGenerator().formJoinString(joins, null);
      } else if (temp instanceof List) {
         if (((List)temp).get(0) instanceof Column) {
            value = getSQLGenerator().formSelectClause((List)temp);
         } else if (((List)temp).get(0) instanceof Join) {
            value = getSQLGenerator().formJoinString((List)temp, null);
         } else if (temp instanceof Column) {
            List li = new ArrayList();
            li.add(temp);
            value = getSQLGenerator().formSelectClause((List)temp);
         } else {
            value = String.valueOf(temp);
         }
      } else if (temp instanceof SortColumn) {
         value = "ORDER BY " + getOrderByClause((SortColumn)temp);
      } else if (temp instanceof GroupByClause) {
         value = getSQLGenerator().getGroupByClause((GroupByClause)temp, null);
      } else {
         value = String.valueOf(temp);
      }

      return value;
   }

   private static String replaceTemplates(String[] constantParts, String[] templateParts, boolean[] isSysHandler, Map templateValues) throws QueryConstructionException {
      if (constantParts != null && templateParts != null) {
         StringBuilder buff = new StringBuilder();
         boolean isWhereAdded = false;
         Range range = null;

         for (int i = 0; i < constantParts.length; i++) {
            buff.append(constantParts[i]);
            if (i < templateParts.length) {
               String template = templateParts[i];
               String value = null;
               if (isSysHandler[i]) {
                  value = getValueFromHandler(template, templateValues);
               } else {
                  if (templateValues == null) {
                     continue;
                  }

                  Object temp = templateValues.get(template);
                  if (temp == null) {
                     continue;
                  }

                  if (temp instanceof SelectQueryStringUtil.SelectQueryTemplateHandler) {
                     value = ((SelectQueryStringUtil.SelectQueryTemplateHandler)temp).getTemplateValue(template, templateValues);
                  } else {
                     if (temp instanceof Range) {
                        range = (Range)temp;
                        continue;
                     }

                     value = getValueFromObject(temp);
                  }
               }

               if (value == null) {
                  throw new QueryConstructionException("Problem while forming the value part of the template " + template);
               }

               if (value.length() > 1) {
                  value = doCriteriaHandling(template, value, isWhereAdded);
               }

               if (!isWhereAdded && (template.startsWith("CRITERIA") || template.startsWith("SAS"))) {
                  isWhereAdded = true;
               }

               buff.append(value);
            }
         }

         return range != null ? SQLStringAPI.getInstance().getSQLForSelectWithRange(buff.toString(), range) : buff.toString();
      } else {
         return null;
      }
   }

   private static String doCriteriaHandling(String template, String value, boolean isWhereAdded) {
      if (template != null && value != null) {
         if (template.startsWith("AND_CRITERIA") || template.startsWith("AND_SAS")) {
            value = "AND " + value.trim();
         } else if (template.startsWith("OR_CRITERIA") || template.startsWith("OR_SAS")) {
            value = "OR " + value.trim();
         } else if (template.startsWith("CRITERIA") || template.startsWith("SAS")) {
            if (isWhereAdded) {
               value = " AND " + value.trim();
            } else {
               value = " WHERE " + value.trim();
            }
         }

         return value;
      } else {
         return value;
      }
   }

   public static boolean isSystemTemplate(String template) {
      Map map = getTableFromCache("SystemTemplateHandler", 2, 3);
      return map.containsKey(template);
   }

   private static String getSystemHandlerClassName(String key) throws QueryConstructionException {
      if (key == null) {
         return null;
      } else {
         Map map = getTableFromCache("SystemTemplateHandler", 2, 3);
         if (map == null) {
            throw new QueryConstructionException("Problem while accessing the table SystemTemplateHandler");
         } else {
            return (String)map.get(key);
         }
      }
   }

   private static String getOrderByClause(SortColumn sortcolumn) throws QueryConstructionException {
      String orderbyClause = null;
      String columnName = getSQLGenerator().getDBSpecificColumnName(sortcolumn.getColumnName());
      String tableName = getSQLGenerator().getDBSpecificTableName(sortcolumn.getTableAlias());
      orderbyClause = tableName + "." + columnName;
      if (!sortcolumn.isAscending()) {
         orderbyClause = orderbyClause + " DESC";
      }

      return orderbyClause;
   }

   public interface SelectQueryTemplateHandler {
      String getTemplateValue(String var1, Map var2);
   }
}
