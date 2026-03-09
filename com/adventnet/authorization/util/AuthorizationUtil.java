package com.adventnet.authorization.util;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.zoho.mickey.bean.BeanHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthorizationUtil {
   private static Logger logger = Logger.getLogger(AuthorizationUtil.class.getName());

   public static Long getServiceIdForApplication(String module) throws DataAccessException {
      Long moduleId = (Long)AuthDBUtil.getObject("Module", "MODULE_ID", "MODULENAME", module);
      return (Long)AuthDBUtil.getObject("AaaModuleService", "SERVICE_ID", "MODULE_ID", moduleId);
   }

   public static Long getServiceId(String serviceName) throws Exception {
      return (Long)AuthDBUtil.getObject("AaaService", "SERVICE_ID", "NAME", serviceName);
   }

   public static String getServiceName(Long serviceId) throws Exception {
      return (String)AuthDBUtil.getObject("AaaService", "NAME", "SERVICE_ID", serviceId);
   }

   public static String getTrustedRole(String modulename) {
      String trustedRole = null;

      try {
         Join module_appserv = new Join("Module", "AaaModuleService", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2);
         Join appserv_serv = new Join("AaaModuleService", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2);
         Join serv_tr = new Join("AaaService", "AaaTrustedRole", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2);
         Join tr_r = new Join("AaaTrustedRole", "AaaRole", new String[]{"TRUSTED_ROLE_ID"}, new String[]{"ROLE_ID"}, 2);
         Criteria criteria = new Criteria(Column.getColumn("Module", "MODULENAME"), modulename, 0);
         SelectQuery sq = new SelectQueryImpl(Table.getTable("Module"));
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.addJoin(module_appserv);
         sq.addJoin(appserv_serv);
         sq.addJoin(serv_tr);
         sq.addJoin(tr_r);
         sq.setCriteria(criteria);
         DataObject dobj = BeanHelper.getCachedPersistenceBean().get(sq);
         logger.log(Level.FINEST, "Trusted Role DataObject obtained is : {0}", dobj);
         trustedRole = (String)dobj.getFirstValue("AaaRole", "NAME");
         logger.log(
            Level.FINEST,
            "TrustedRole obtained for module : {0}, Service : {1} is : {2}",
            new Object[]{modulename, dobj.getFirstValue("AaaService", "NAME"), trustedRole}
         );
      } catch (DataAccessException var9) {
         logger.log(Level.FINEST, "DataAccessException caught while trying to get trusted role for application : {0}", var9.getMessage());
      } catch (Exception var10) {
         logger.log(Level.FINEST, "Exception caught while trying to get trusted role for application : {0}", (Throwable)var10);
      }

      return trustedRole;
   }

   public static List getTablesFromQuery(SelectQuery sq) {
      List toReturn = new ArrayList();
      List colList = sq.getSelectColumns();
      List tabList = sq.getTableList();

      for (int i = 0; i < colList.size(); i++) {
         Column col = (Column)colList.get(i);
         if (col.getColumnName().equals("*") && col.getTableAlias() == null) {
            return tabList;
         }

         String tableAlias = col.getTableAlias();

         for (int j = 0; j < tabList.size(); j++) {
            if (((Table)tabList.get(j)).getTableAlias().equals(tableAlias)) {
               toReturn.add(tabList.get(j));
               break;
            }
         }
      }

      return toReturn;
   }

   public static SelectQuery getSelectQueryForTotal(SelectQuery selectQuery) {
      List tables = selectQuery.getTableList();
      List joins = selectQuery.getJoins();
      List groupByColumns = selectQuery.getGroupByColumns();
      Criteria criteria = selectQuery.getCriteria();
      Table baseTable = (Table)tables.remove(0);
      SelectQuery var10 = new SelectQueryImpl(baseTable);
      int size = tables.size();

      for (int i = 0; i < size; i++) {
         Join join = (Join)joins.get(i);
         var10.addJoin(join);
      }

      var10.addGroupByColumns(groupByColumns);
      var10.setCriteria(criteria);
      Column pkColumn = Column.getColumn(null, "*");
      Column countStar = pkColumn.count();
      var10.addSelectColumn(countStar);
      return var10;
   }

   public static int getCount(Iterator it) {
      int i;
      for (i = 0; it.hasNext(); i++) {
         it.next();
      }

      return i;
   }

   public static HashMap getTableAliasForSQ(SelectQuery sq) {
      List tmpList = sq.getTableList();
      HashMap toReturn = new HashMap();

      for (int i = 0; i < tmpList.size(); i++) {
         List ls = new ArrayList();
         Table table = (Table)tmpList.get(i);
         if (toReturn.containsKey(table.getTableName())) {
            ls = (List)toReturn.get(table.getTableName());
            ls.add(table.getTableAlias());
         } else {
            ls.add(table.getTableAlias());
         }

         toReturn.put(table.getTableName(), ls);
      }

      logger.log(Level.FINEST, " Table Name Alias map returned is {0}", toReturn);
      return toReturn;
   }

   public static boolean isTablePresentInJoin(String tablename, List joinList) {
      logger.log(Level.FINEST, " isTablePresentInJoin - Joins {0} for table {1} ", new Object[]{joinList, tablename});
      boolean isPresent = false;
      if (tablename == null) {
         return isPresent;
      } else {
         for (int i = 0; i < joinList.size(); i++) {
            if (((Join)joinList.get(i)).getBaseTableAlias().equals(tablename) || ((Join)joinList.get(i)).getReferencedTableAlias().equals(tablename)) {
               isPresent = true;
            }
         }

         logger.log(Level.FINEST, "isTablePresentInJoin returning : {0}", new Boolean(isPresent));
         return isPresent;
      }
   }

   public static Map getRowAsMap(Row row) {
      Map nameValueMap = new HashMap();
      List colNames = row.getColumns();

      for (int i = 0; i < colNames.size(); i++) {
         Column tmpCol = Column.getColumn(row.getTableName(), (String)colNames.get(i));
         nameValueMap.put(tmpCol, row.get((String)colNames.get(i)));
      }

      return nameValueMap;
   }

   public static List getCriteriaAsList(Criteria criteria) {
      logger.log(Level.FINEST, "Criteria comming for getCriteria is {0}", criteria);
      List toReturn = new ArrayList();
      if (criteria == null) {
         return toReturn;
      } else {
         String operator = criteria.getOperator();
         Criteria rightCriteria = criteria.getRightCriteria();
         Criteria leftCriteria = criteria.getLeftCriteria();
         logger.log(Level.FINEST, " Left Criteria being handled is {0}", leftCriteria);
         if (leftCriteria != null) {
            List criList = getCriteriaAsList(leftCriteria);
            logger.log(Level.FINEST, " Returned Left Criteria are {0}", criList);
            toReturn.addAll(criList);
         }

         logger.log(Level.FINEST, " Right Criteria being handled is {0}", rightCriteria);
         if (rightCriteria != null) {
            List criList = getCriteriaAsList(rightCriteria);
            logger.log(Level.FINEST, " Returned Right Criteria are {0}", criList);
            toReturn.addAll(criList);
         }

         if (rightCriteria == null && leftCriteria == null) {
            toReturn.add(criteria);
         }

         return toReturn;
      }
   }

   public static boolean isTablePresentInList(List tableList, String tableName) {
      logger.log(Level.FINEST, "isTablePresentInList for List {0} for table {1} ", new Object[]{tableList, tableName});
      if (tableName == null) {
         return false;
      } else {
         int size = tableList.size();

         for (int i = 0; i < size; i++) {
            if (tableName.equals(((Table)tableList.get(i)).getTableName())) {
               return true;
            }
         }

         logger.log(Level.FINEST, " returning false ");
         return false;
      }
   }

   public static List trimJoins(SelectQuery sq, List joins) {
      logger.log(Level.FINEST, " Trimming Joins List  {0} for Select Query {1} ", new Object[]{joins, sq});
      List toReturn = new ArrayList();
      List tableList = sq.getTableList();

      for (int i = 0; i < joins.size(); i++) {
         Join ji = (Join)joins.get(i);
         String baseTableName = ji.getBaseTableName();
         String refTableName = ji.getReferencedTableName();
         if (!isTablePresentInList(tableList, baseTableName) || !isTablePresentInList(tableList, refTableName)) {
            toReturn.add(ji);
         }
      }

      logger.log(Level.FINEST, " Joins list after trimming is {0}", toReturn);
      return toReturn;
   }

   public static boolean paramsMatches(Class[] incommingParams, String[] defParams) {
      logger.log(Level.FINEST, "param matches called");
      if (incommingParams.length != defParams.length) {
         logger.log(Level.FINEST, " Argument length doesn't matches {0}  {1}", new Object[]{new Integer(incommingParams.length), new Integer(defParams.length)});
         return false;
      } else {
         for (int i = 0; i < defParams.length; i++) {
            logger.log(Level.FINEST, " Method param defined {0} incomming {1} ", new Object[]{defParams[i], incommingParams[i]});
            if (!incommingParams[i].getName().equals(defParams[i])) {
               return false;
            }
         }

         return true;
      }
   }

   public static boolean isAuthznReqForModule(String module) {
      logger.log(Level.FINEST, "isAuthznReqForModule invoked for module : {0}", module);

      try {
         DataObject moduleDO = BeanHelper.getCachedPersistenceBean().get("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), module, 0));
         if (moduleDO != null && moduleDO.containsTable("Module")) {
            Long moduleId = (Long)moduleDO.getRow("Module").get("MODULE_ID");
            DataObject disableDO = BeanHelper.getCachedPersistenceBean()
               .get("AaaDisableAuth", new Criteria(Column.getColumn("AaaDisableAuth", "MODULE_ID"), moduleId, 0));
            return !disableDO.containsTable("AaaDisableAuth");
         } else {
            return true;
         }
      } catch (DataAccessException var4) {
         var4.printStackTrace();
         logger.log(Level.SEVERE, "DataAccessException caught while trying to check isAuthznReqForModule {0}", var4.getMessage());
         return true;
      }
   }

   public static Iterator getModulesForService(String serviceName) throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaService"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addJoin(new Join("AaaService", "AaaModuleService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      sq.addJoin(new Join("AaaModuleService", "Module", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2));
      sq.setCriteria(new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0));
      DataObject dobj = null;

      try {
         dobj = BeanHelper.getCachedPersistenceBean().get(sq);
      } catch (Exception var4) {
         throw new DataAccessException("Exception occured while fetching dataobject", var4);
      }

      return dobj.getRows("Module");
   }

   public static List getTablesForModule(String moduleName) {
      List tableNameList = new ArrayList();
      if (moduleName == null) {
         return tableNameList;
      } else {
         try {
            DataDictionary dd = MetaDataUtil.getDataDictionary(moduleName);
            if (dd == null) {
               return tableNameList;
            }

            List tableDefnList = dd.getTableDefinitions();
            int size = tableDefnList.size();
            TableDefinition tableDefn = null;

            for (int i = 0; i < size; i++) {
               tableDefn = (TableDefinition)tableDefnList.get(i);
               tableNameList.add(tableDefn.getTableName());
            }
         } catch (MetaDataException var7) {
            logger.log(Level.SEVERE, "MetaDataException occured while fetching tablenames for module : {0}", (Throwable)var7);
         }

         logger.log(Level.FINEST, "tablenames obtained for module : {0} is {1}", new Object[]{moduleName, tableNameList});
         return tableNameList;
      }
   }

   public static DataObject createPermissionForSelectQuery(SelectQuery query, String pname, String ptype, String serviceName) {
      DataObject returnObj = null;
      logger.log(Level.FINEST, "creating simple permission for selectquery : {0} with access type {1}", new Object[]{query, ptype});
      if (query != null) {
         try {
            List tables = query.getTableList();
            List joins = query.getJoins();
            List selectColumns = query.getSelectColumns();
            Criteria criteria = query.getCriteria();
            List criteriaList = getCriteriaAsList(criteria);
            System.out.println("criteriaList in sq is... " + criteriaList);
            Table baseTable = (Table)tables.remove(0);
            Criteria tblPermCrit = null;
            Persistence persistence = BeanHelper.getPersistenceBean();
            DataObject dobj = persistence.constructDataObject();
            long permissionId = getPermissionID(pname);
            if (permissionId == -1L) {
               Row permRow = new Row("AaaPermission");
               permRow.set("SERVICE_ID", getServiceId(serviceName));
               permRow.set("PERMISSION_NAME", pname);
               dobj.addRow(permRow);

               for (int cr = 0; cr < criteriaList.size(); cr++) {
                  Criteria andCrit = (Criteria)criteriaList.get(cr);
                  if (andCrit.getColumn().getTableAlias().equalsIgnoreCase(baseTable.getTableName())) {
                     if (tblPermCrit != null) {
                        tblPermCrit.and(andCrit);
                     } else {
                        tblPermCrit = andCrit;
                     }
                  }
               }

               Row tblPermRow = new Row("AaaTablePermission");
               tblPermRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
               tblPermRow.set("TABLE_NAME", baseTable.getTableName());
               tblPermRow.set("ACCESS_TYPE", ptype);
               if (tblPermCrit != null) {
                  tblPermRow.set("CRITERIA", tblPermCrit.toString());
               }

               dobj.addRow(tblPermRow);

               for (int j = 0; j < selectColumns.size(); j++) {
                  Column selectColumn = (Column)selectColumns.get(j);
                  String colName = selectColumn.getColumnName();
                  if (!colName.equals("*")) {
                     Row readtblPermRow = new Row("AaaTableReadPermission");
                     readtblPermRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
                     readtblPermRow.set("TABLE_NAME", selectColumn.getTableAlias());
                     readtblPermRow.set("COLUMN_NAME", colName);
                     dobj.addRow(readtblPermRow);
                  }
               }

               for (int i = 0; i < joins.size(); i++) {
                  Join jx = (Join)joins.get(i);
                  Criteria impPermCrit = null;

                  for (int impcr = 0; impcr < criteriaList.size(); impcr++) {
                     Criteria andCrit = (Criteria)criteriaList.get(impcr);
                     if (andCrit.getColumn().getTableAlias().equalsIgnoreCase(jx.getReferencedTableName())) {
                        if (impPermCrit != null) {
                           impPermCrit = impPermCrit.and(andCrit);
                        } else {
                           impPermCrit = andCrit;
                        }
                     }
                  }

                  Row impRow = new Row("AaaImpliedPermission");
                  impRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
                  impRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());
                  impRow.set("IMPLIED_BY_TABLE_NAME", jx.getBaseTableName());
                  if (impPermCrit != null) {
                     impRow.set("CRITERIA", impPermCrit.toString());
                  }

                  dobj.addRow(impRow);

                  for (int k = 0; k < jx.getReferencedTableColumns().length; k++) {
                     Row imptcRow = new Row("AaaImpliedTableColumn");
                     imptcRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
                     imptcRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());
                     imptcRow.set("COLUMN_NAME", jx.getReferencedTableColumn(k));
                     imptcRow.set("COLUMN_ORDER", new Long(k));
                     dobj.addRow(imptcRow);
                  }

                  for (int kk = 0; kk < jx.getBaseTableColumns().length; kk++) {
                     Row impbtcRow = new Row("AaaImpliedByTableColumn");
                     impbtcRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
                     impbtcRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());
                     impbtcRow.set("IMPLIED_BY_TABLE_NAME", jx.getBaseTableName());
                     impbtcRow.set("COLUMN_NAME", jx.getBaseTableColumn(kk));
                     impbtcRow.set("COLUMN_ORDER", new Long(kk));
                     dobj.addRow(impbtcRow);
                  }
               }

               returnObj = persistence.add(dobj);
               logger.log(Level.FINEST, "permission dobj is : {0}", new Object[]{dobj});
            } else {
               persistence.delete(new Criteria(Column.getColumn("AaaImpliedPermission", "PERMISSION_ID"), new Long(permissionId), 0));
               persistence.delete(new Criteria(Column.getColumn("AaaTableUpdatePermission", "PERMISSION_ID"), new Long(permissionId), 0));
               persistence.delete(new Criteria(Column.getColumn("AaaTableReadPermission", "PERMISSION_ID"), new Long(permissionId), 0));
               DataObject tblpermobj = persistence.get(
                  "AaaTablePermission", new Criteria(Column.getColumn("AaaTablePermission", "PERMISSION_ID"), new Long(permissionId), 0)
               );

               for (int crx = 0; crx < criteriaList.size(); crx++) {
                  Criteria andCrit = (Criteria)criteriaList.get(crx);
                  if (andCrit.getColumn().getTableAlias().equalsIgnoreCase(baseTable.getTableName())) {
                     if (tblPermCrit != null) {
                        tblPermCrit.and(andCrit);
                     } else {
                        tblPermCrit = andCrit;
                     }
                  }
               }

               Row tblPermRow = tblpermobj.getRow("AaaTablePermission");
               tblPermRow.set("TABLE_NAME", baseTable.getTableName());
               tblPermRow.set("ACCESS_TYPE", ptype);
               if (tblPermCrit != null) {
                  tblPermRow.set("CRITERIA", tblPermCrit.toString());
               } else {
                  tblPermRow.set("CRITERIA", null);
               }

               tblpermobj.updateRow(tblPermRow);
               persistence.update(tblpermobj);

               for (int k = 0; k < selectColumns.size(); k++) {
                  Column selectColumn = (Column)selectColumns.get(k);
                  String colName = selectColumn.getColumnName();
                  if (!colName.equals("*")) {
                     Row readtblPermRow = new Row("AaaTableReadPermission");
                     readtblPermRow.set("PERMISSION_ID", new Long(permissionId));
                     readtblPermRow.set("TABLE_NAME", selectColumn.getTableAlias());
                     readtblPermRow.set("COLUMN_NAME", colName);
                     dobj.addRow(readtblPermRow);
                  }
               }

               for (int i = 0; i < joins.size(); i++) {
                  Join jx = (Join)joins.get(i);
                  Criteria impPermCrit = null;

                  for (int impcrx = 0; impcrx < criteriaList.size(); impcrx++) {
                     Criteria andCrit = (Criteria)criteriaList.get(impcrx);
                     if (andCrit.getColumn().getTableAlias().equalsIgnoreCase(jx.getReferencedTableName())) {
                        if (impPermCrit != null) {
                           impPermCrit.and(andCrit);
                        } else {
                           impPermCrit = andCrit;
                        }
                     }
                  }

                  Row impRow = new Row("AaaImpliedPermission");
                  impRow.set("PERMISSION_ID", new Long(permissionId));
                  impRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());
                  impRow.set("IMPLIED_BY_TABLE_NAME", jx.getBaseTableName());
                  if (impPermCrit != null) {
                     impRow.set("CRITERIA", impPermCrit.toString());
                  }

                  dobj.addRow(impRow);
                  Row imptcRow = new Row("AaaImpliedTableColumn");
                  imptcRow.set("PERMISSION_ID", new Long(permissionId));
                  imptcRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());

                  for (int kx = 0; kx < jx.getReferencedTableColumns().length; kx++) {
                     imptcRow.set("COLUMN_NAME", jx.getReferencedTableColumn(kx));
                     imptcRow.set("COLUMN_ORDER", new Long(kx));
                     dobj.addRow(imptcRow);
                  }

                  Row impbtcRow = new Row("AaaImpliedByTableColumn");
                  impbtcRow.set("PERMISSION_ID", new Long(permissionId));
                  impbtcRow.set("IMPLIED_TABLE_NAME", jx.getReferencedTableName());
                  impbtcRow.set("IMPLIED_BY_TABLE_NAME", jx.getBaseTableName());

                  for (int kk = 0; kk < jx.getBaseTableColumns().length; kk++) {
                     impbtcRow.set("COLUMN_NAME", jx.getBaseTableColumn(kk));
                     impbtcRow.set("COLUMN_ORDER", new Long(kk));
                     dobj.addRow(impbtcRow);
                  }
               }

               returnObj = persistence.add(dobj);
               logger.log(Level.FINEST, "updated permission dobj is : {0}", new Object[]{dobj});
            }
         } catch (DataAccessException var25) {
            var25.printStackTrace();
            logger.log(Level.SEVERE, "DataAccessException caught while trying to create permissions for selectquery {0}", var25.getMessage());
         } catch (Exception var26) {
            var26.printStackTrace();
            logger.log(Level.SEVERE, "Exception caught in create permissions for selectquery {0}", var26.getMessage());
         }
      } else {
         logger.log(Level.SEVERE, "permissions for selectquery not created since selectquery is NULL");
      }

      return returnObj;
   }

   public static DataObject createSimplePermission(String permName, String tableName, String type, String criteria, String serviceName) {
      DataObject returnObj = null;
      logger.log(Level.FINEST, "creating simple permission for table : {0} with access {1} ", new Object[]{tableName, type});

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         long permissionId = getPermissionID(permName);
         if (permissionId == -1L) {
            Row permRow = new Row("AaaPermission");
            permRow.set("PERMISSION_NAME", permName);
            permRow.set("SERVICE_ID", getServiceId(serviceName));
            dobj.addRow(permRow);
            Row tablepermRow = new Row("AaaTablePermission");
            tablepermRow.set("PERMISSION_ID", permRow.get("PERMISSION_ID"));
            tablepermRow.set("TABLE_NAME", tableName);
            tablepermRow.set("CRITERIA", criteria);
            tablepermRow.set("ACCESS_TYPE", type);
            dobj.addRow(tablepermRow);
            returnObj = persistence.add(dobj);
            logger.log(Level.FINEST, "simple permission dobj is : {0}", new Object[]{dobj});
         } else {
            DataObject tblpermobj = persistence.get(
               "AaaTablePermission", new Criteria(Column.getColumn("AaaTablePermission", "PERMISSION_ID"), new Long(permissionId), 0)
            );
            Row tblPermRow = tblpermobj.getRow("AaaTablePermission");
            tblPermRow.set("TABLE_NAME", tableName);
            tblPermRow.set("ACCESS_TYPE", type);
            tblPermRow.set("CRITERIA", criteria);
            tblpermobj.updateRow(tblPermRow);
            returnObj = persistence.update(tblpermobj);
            logger.log(Level.FINEST, "updated simple permission dobj is : {0}", new Object[]{dobj});
         }
      } catch (DataAccessException var12) {
         var12.printStackTrace();
         logger.log(Level.FINEST, "DataAccessException caught while trying to create simple permissions for table {0}", var12.getMessage());
      } catch (Exception var13) {
         var13.printStackTrace();
         logger.log(Level.FINEST, "Exception caught in create simple permission {0}", var13.getMessage());
      }

      return returnObj;
   }

   public static DataObject addRole(String roleName, String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         Row userRow = new Row("AaaRole");
         userRow.set("NAME", roleName);
         userRow.set("SERVICE_ID", getServiceId(serviceName));
         dobj.addRow(userRow);
         returnObj = persistence.add(dobj);
      } catch (DataAccessException var6) {
         logger.log(Level.FINEST, "DataAccessException caught while trying to create a role {0}", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.FINEST, "Exception caught in create role {0}", var7.getMessage());
      }

      return returnObj;
   }

   public static DataObject addImpliedRole(String roleName, String impRoleName, String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         Row impRow = new Row("AaaImpliedRole");
         impRow.set("ROLE_ID", getRoleID(roleName, serviceName));
         impRow.set("IMPLIEDROLE_ID", getRoleID(impRoleName, serviceName));
         dobj.addRow(impRow);
         returnObj = persistence.add(dobj);
      } catch (DataAccessException var7) {
         logger.log(Level.FINEST, "DataAccessException caught while trying to create a implied role {0}", var7.getMessage());
      } catch (Exception var8) {
         logger.log(Level.FINEST, "Exception caught in create implied role {0}", var8.getMessage());
      }

      return returnObj;
   }

   public static DataObject addImpliedRoles(String roleName, List impRoleList, String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         Long roleId = getRoleID(roleName, serviceName);

         for (int i = 0; i < impRoleList.size(); i++) {
            Row impRow = new Row("AaaImpliedRole");
            impRow.set("ROLE_ID", roleId);
            impRow.set("IMPLIEDROLE_ID", getRoleID((String)impRoleList.get(i), serviceName));
            dobj.addRow(impRow);
         }

         returnObj = persistence.add(dobj);
      } catch (DataAccessException var9) {
         logger.log(Level.FINEST, "DataAccessException caught while trying to create a implied role list {0}", var9.getMessage());
      } catch (Exception var10) {
         logger.log(Level.FINEST, "Exception caught in create implied role list {0}", var10.getMessage());
      }

      return returnObj;
   }

   public static Long getPermissionID(String pName) throws DataAccessException {
      Criteria ct = new Criteria(Column.getColumn("AaaPermission", "PERMISSION_NAME"), pName, 0);
      DataObject permDO = BeanHelper.getCachedPersistenceBean().get("AaaPermission", ct);
      return permDO != null && permDO.containsTable("AaaPermission") ? (Long)permDO.getRow("AaaPermission").get("PERMISSION_ID") : new Long(-1L);
   }

   public static Long getRoleID(String rName, String sName) throws DataAccessException, Exception {
      Criteria ct = new Criteria(Column.getColumn("AaaRole", "NAME"), rName, 0);
      Criteria ct2 = ct.and(new Criteria(Column.getColumn("AaaRole", "SERVICE_ID"), getServiceId(sName), 0));
      DataObject roleDO = BeanHelper.getCachedPersistenceBean().get("AaaRole", ct2);
      return roleDO != null && roleDO.containsTable("AaaRole") ? (Long)roleDO.getRow("AaaRole").get("ROLE_ID") : new Long(-1L);
   }

   public static DataObject assignPermissionToRole(String pName, String rName, String sName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         Row aceRow = new Row("AaaAce");
         aceRow.set("PERMISSION_ID", getPermissionID(pName));
         aceRow.set("ROLE_ID", getRoleID(rName, sName));
         dobj.addRow(aceRow);
         returnObj = persistence.add(dobj);
      } catch (DataAccessException var7) {
         logger.log(Level.FINEST, "DataAccessException caught while assigning perm. to role {0}", var7.getMessage());
      } catch (Exception var8) {
         logger.log(Level.FINEST, "Exception caught in assigning perm. to role {0}", var8.getMessage());
      }

      return returnObj;
   }

   public static DataObject assignPermissionsToRoles(List pName, List rName, String sName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();

         for (int i = 0; i < rName.size(); i++) {
            Long roleId = getRoleID((String)rName.get(i), sName);

            for (int j = 0; j < pName.size(); j++) {
               Row aceRow = new Row("AaaAce");
               aceRow.set("PERMISSION_ID", getPermissionID((String)pName.get(j)));
               aceRow.set("ROLE_ID", roleId);
               dobj.addRow(aceRow);
            }
         }

         returnObj = persistence.add(dobj);
      } catch (DataAccessException var10) {
         logger.log(Level.FINEST, "DataAccessException caught while assigning permlist. to rolelist {0}", var10.getMessage());
         var10.printStackTrace();
      } catch (Exception var11) {
         logger.log(Level.FINEST, "Exception caught in assigning permlist. to rolelist {0}", var11.getMessage());
         var11.printStackTrace();
      }

      return returnObj;
   }

   public static DataObject assignRoleToAccount(String roleName, String loginName, String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();
         Row authRole = new Row("AaaAuthorizedRole");
         authRole.set("ROLE_ID", getRoleID(roleName, serviceName));
         authRole.set("ACCOUNT_ID", AuthUtil.getAccountId(loginName, serviceName));
         dobj.addRow(authRole);
         returnObj = persistence.add(dobj);
      } catch (DataAccessException var7) {
         logger.log(Level.FINEST, "DataAccessException caught while assigning roles to account {0}", var7.getMessage());
         var7.printStackTrace();
      } catch (Exception var8) {
         logger.log(Level.FINEST, "Exception caught in assigning roles to account {0}", var8.getMessage());
      }

      return returnObj;
   }

   public static DataObject assignRolesToAccounts(List roleName, List loginName, String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         DataObject dobj = persistence.constructDataObject();

         for (int i = 0; i < loginName.size(); i++) {
            Long accountId = AuthUtil.getAccountId((String)loginName.get(i), serviceName);

            for (int j = 0; j < roleName.size(); j++) {
               Row authRole = new Row("AaaAuthorizedRole");
               authRole.set("ROLE_ID", getRoleID((String)roleName.get(j), serviceName));
               authRole.set("ACCOUNT_ID", accountId);
               dobj.addRow(authRole);
            }
         }

         returnObj = persistence.add(dobj);
      } catch (DataAccessException var10) {
         logger.log(Level.FINEST, "DataAccessException caught while assigning roles to account {0}", var10.getMessage());
      } catch (Exception var11) {
         logger.log(Level.FINEST, "Exception caught in assigning roles to account {0}", var11.getMessage());
      }

      return returnObj;
   }

   public static DataObject getPermissionsForService(String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         Table tbl = Table.getTable("AaaPermission");
         SelectQuery sq = new SelectQueryImpl(tbl);
         Column c = Column.getColumn(null, "*");
         sq.addSelectColumn(c);
         sq.addJoin(new Join("AaaPermission", "AaaSimplePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaPermission", "AaaMethodPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaMethodPermission", "AaaMethodParams", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaPermission", "AaaTablePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaTablePermission", "AaaTableUpdatePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaTablePermission", "AaaTableReadPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaTablePermission", "AaaImpliedPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaImpliedPermission", "AaaImpliedTableColumn", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaImpliedPermission", "AaaImpliedByTableColumn", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaPermission", "AaaAce", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
         sq.addJoin(new Join("AaaPermission", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 1));
         if (serviceName != null) {
            sq.setCriteria(new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0));
         }

         returnObj = persistence.get(sq);
      } catch (DataAccessException var6) {
         logger.log(Level.FINEST, "DataAccessException caught while getting permissions for service {0}", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.FINEST, "Exception caught while getting permissions for service {0}", var7.getMessage());
      }

      return returnObj;
   }

   public static DataObject getRolesForService(String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         Table tble = Table.getTable("AaaRole");
         SelectQuery sqy = new SelectQueryImpl(tble);
         Column cln = Column.getColumn(null, "*");
         sqy.addSelectColumn(cln);
         sqy.addJoin(new Join("AaaRole", "AaaRoleToCategory", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRoleToCategory", "AaaRoleCategory", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaRoleOwner", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaImpliedRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaAuthorizedRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaTrustedRole", new String[]{"ROLE_ID"}, new String[]{"TRUSTED_ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaAce", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         sqy.addJoin(new Join("AaaRole", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 1));
         if (serviceName != null) {
            sqy.setCriteria(new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0));
         }

         returnObj = persistence.get(sqy);
      } catch (DataAccessException var6) {
         logger.log(Level.FINEST, "DataAccessException caught while getting roles for service {0}", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.FINEST, "Exception caught while getting roles for service {0}", var7.getMessage());
      }

      return returnObj;
   }

   public static DataObject getAccountsForService(String serviceName) {
      DataObject returnObj = null;

      try {
         Persistence persistence = BeanHelper.getPersistenceBean();
         SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(new Join("AaaLogin", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
         query.addJoin(new Join("AaaUser", "AaaUserStatus", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
         query.addJoin(new Join("AaaUser", "AaaUserProfile", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
         query.addJoin(new Join("AaaUserProfile", "AaaGenderHonorific", new String[]{"GH_ID"}, new String[]{"GH_ID"}, 1));
         query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         query.addJoin(new Join("AaaAccount", "AaaAccountStatus", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
         query.addJoin(new Join("AaaAccount", "AaaAccBadLoginStatus", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
         query.addJoin(new Join("AaaAccount", "AaaAccAdminProfile", new String[]{"ACCOUNTPROFILE_ID"}, new String[]{"ACCOUNTPROFILE_ID"}, 1));
         query.addJoin(new Join("AaaAccount", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
         query.addJoin(new Join("AaaAccount", "AaaAccPassword", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
         query.addJoin(new Join("AaaAccPassword", "AaaPassword", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 2));
         query.addJoin(new Join("AaaPassword", "AaaPasswordProfile", new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, 1));
         query.addJoin(new Join("AaaPassword", "AaaPasswordRule", new String[]{"PASSWDRULE_ID"}, new String[]{"PASSWDRULE_ID"}, 1));
         query.addJoin(new Join("AaaPassword", "AaaPasswordStatus", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1));
         query.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
         query.addJoin(new Join("AaaAuthorizedRole", "AaaRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
         if (serviceName != null) {
            Criteria criteria = new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0);
            query.setCriteria(criteria);
         }

         returnObj = persistence.get(query);
      } catch (DataAccessException var5) {
         logger.log(Level.FINEST, "DataAccessException caught while getting accounts for service {0}", var5.getMessage());
      } catch (Exception var6) {
         logger.log(Level.FINEST, "Exception caught while getting accounts for service {0}", var6.getMessage());
      }

      return returnObj;
   }

   public static DataObject getCompleteAuthDetails(String serviceName) throws DataAccessException {
      DataObject returnObj = getPermissionsForService(serviceName);
      returnObj.merge(getRolesForService(serviceName));
      returnObj.merge(getAccountsForService(serviceName));
      return returnObj;
   }

   public static DataObject getCompleteAuthDetails() throws DataAccessException {
      String serviceName = null;
      return getCompleteAuthDetails(serviceName);
   }

   public static DataObject createPermissionForPersonality(String personalityName, String pname, String ptype, String serviceName) {
      SelectQuery personalitySQ = null;
      logger.log(Level.FINEST, "creating permission for personality {0} with access {1} ", new Object[]{personalityName, ptype});

      try {
         List tblList = PersonalityConfigurationUtil.getConstituentTables(personalityName);
         Criteria ct = null;
         personalitySQ = QueryConstructor.get(tblList, ct);
      } catch (DataAccessException var7) {
         var7.printStackTrace();
         logger.log(Level.SEVERE, "DataAccessException caught while trying to create permissions for personality {0}", var7.getMessage());
      }

      return createPermissionForSelectQuery(personalitySQ, pname, ptype, serviceName);
   }

   public static DataObject createPermissionForPersonality(String personalityName, String pname, String ptype, Criteria crit, String serviceName) {
      SelectQuery personalitySQ = null;
      logger.log(Level.FINEST, "creating permission for personality {0} with access {1} ", new Object[]{personalityName, ptype});

      try {
         List tblList = PersonalityConfigurationUtil.getConstituentTables(personalityName);
         Criteria ct = null;
         personalitySQ = QueryConstructor.get(tblList, ct);
         personalitySQ.setCriteria(crit);
         System.out.println("select query for personality is " + personalitySQ);
      } catch (DataAccessException var8) {
         var8.printStackTrace();
         logger.log(Level.SEVERE, "DataAccessException caught while trying to create permissions for personality {0}", var8.getMessage());
      }

      return createPermissionForSelectQuery(personalitySQ, pname, ptype, serviceName);
   }
}
