package com.adventnet.authorization;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.authorization.util.AuthorizationUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.lang.reflect.Method;
import java.rmi.RemoteException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthorizationEngine {
   private static Logger logger = null;
   private static HashMap ejbToModuleMap = null;
   private static HashMap tableToTrustedRoleMap = new HashMap();
   public static boolean isLocal = false;
   private static boolean fGAEnabled = false;
   private static boolean cGAEnabled = false;
   private static HashMap fGAEnabledMap = new HashMap();
   private static int aliasCount = 0;
   private static List simplePermTableList = null;

   public static void checkPermission(String beanName, Method method, Object[] arguments) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "check permission called for bean : {0}, method : {1} & args {1}", new Object[]{beanName, method, arguments});
      Credential credential = AuthUtil.getUserCredential();
      String principalname = null;
      if (!getCGAEnabled()) {
         logger.log(Level.FINE, "CGA is disabled in the system. Ignoring Authorization check");
      } else if (credential == null) {
         logger.log(Level.FINE, "Privileged Thread. CGA not required. i.e, Credential is null.");
      } else {
         principalname = credential.getLoginName();
         logger.log(Level.FINEST, "checking method permission for user : {0}", principalname);
         List roles = getAuthorizedRoles();
         if (roles == null) {
            String message = "User - " + principalname + "- do not have permission to access. No roles assigned to user";
            logger.log(Level.FINEST, message);
            throw new AuthorizationException(message);
         } else if (!isTrustedRoleRequestForCGA(beanName, roles)) {
            DataObject methPermission = getmethodPermission();

            for (int rNo = 0; rNo < roles.size(); rNo++) {
               Long roleId = (Long)AuthDBUtil.getObject("AaaRole", "ROLE_ID", "NAME", (String)roles.get(rNo));
               Column rid = Column.getColumn("AaaAce", "ROLE_ID");
               rid.setType(-5);
               Criteria condition = new Criteria(rid, roleId, 0);
               Join join = new Join("AaaAce", "AaaMethodPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 2);
               Iterator it = methPermission.getRows("AaaAce", condition, join);
               if (it != null && it.hasNext()) {
                  Row mpRow = new Row("AaaMethodPermission");

                  while (it.hasNext()) {
                     Row ace = (Row)it.next();
                     Long permissionId = (Long)ace.get("PERMISSION_ID");
                     mpRow.set("PERMISSION_ID", permissionId);
                     Row mp_row = methPermission.getFirstRow("AaaMethodPermission", mpRow);
                     String bean = (String)mp_row.get("BEAN_NAME");
                     if (bean.equals("*") || beanName == null || bean.equals(beanName)) {
                        String methodName = (String)mp_row.get("METHOD_NAME");
                        if (methodName.equals("*")) {
                           logger.log(Level.FINE, " Methods in this Bean are not access restricted for the role {0} ", roles.get(rNo));
                           return;
                        }

                        if (!methodName.equals(method.getName())) {
                           logger.log(
                              Level.FINEST,
                              " Method name doesn't matches method permission defined, name is {0} incomming request is {1} ",
                              new Object[]{methodName, method.getName()}
                           );
                        } else {
                           logger.log(
                              Level.FINEST,
                              " Method name matches method permission defined, name is {0} incomming request is {1} ",
                              new Object[]{methodName, method.getName()}
                           );
                           String[] params = getMethodParams(permissionId, methPermission);
                           if (AuthorizationUtil.paramsMatches(method.getParameterTypes(), params)) {
                              logger.log(Level.FINE, " Method permission granted ");
                              return;
                           }
                        }
                     }
                  }
               }
            }

            String formattedMsg = "User - " + principalname + " do not have permission to access method - " + method;
            logger.log(Level.FINEST, formattedMsg);
            throw new AuthorizationException(formattedMsg);
         }
      }
   }

   private static boolean isTrustedRoleRequestForCGA(String beanName, List roles) {
      String modulename = null;
      if (ejbToModuleMap == null) {
         logger.log(Level.SEVERE, "ejbToModuleMap is null. Skipping TrustedRole check");
         return false;
      } else {
         logger.log(Level.FINEST, "ejbToModuleMap is : {0}", ejbToModuleMap);
         if (ejbToModuleMap.containsKey(beanName)) {
            logger.log(Level.FINEST, "ejbToModuleMap contains bean : {0}", beanName);
            modulename = (String)ejbToModuleMap.get(beanName);
            logger.log(Level.FINEST, "module name obtained from map is : {0}", modulename);
            if (modulename == null) {
               logger.log(Level.WARNING, "module name obtained for bean : {0} is null. Ignoring trusted role check");
               return false;
            }

            if (!AuthorizationUtil.isAuthznReqForModule(modulename)) {
               logger.log(Level.FINEST, "authorization not required for module as no roles exist for the module");
               return true;
            }

            String trustedRole = AuthorizationUtil.getTrustedRole(modulename);
            if (trustedRole == null) {
               logger.log(Level.WARNING, "trusted role obtained for module : {0} is null. return false");
               return false;
            }

            logger.log(Level.FINEST, "trustedRole obtained for the application is : {0}", trustedRole);
            if (roles.contains(trustedRole)) {
               logger.log(Level.FINEST, "bean : {0} is accessed via trusted role : {1}", new String[]{beanName, trustedRole});
               return true;
            }
         }

         return false;
      }
   }

   public static void checkPermission(Method method, Object[] arguments) throws DataAccessException, RemoteException {
      checkPermission(null, method, arguments);
   }

   public static boolean isFGARequired() throws DataAccessException, RemoteException {
      if (!getFGAEnabled()) {
         logger.log(Level.FINE, "FGA is disabled in the system. return");
         return false;
      } else if (AuthUtil.getUserCredential() == null) {
         logger.log(Level.FINE, "privileged thread, hence FGA not required");
         return false;
      } else {
         return true;
      }
   }

   public static void checkUpdatedColumn(DataObject dao) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "checkUpdatedColumn invoked with DO : {0}", dao);
      if (isFGARequired()) {
         List tables = dao.getTableNames();
         if (tables.size() == 0) {
            logger.log(Level.FINER, "list of tables obtained from DO empty, hence no authorization check required. return");
         } else {
            List roles = getAuthorizedRoles();
            String principalname = AuthUtil.getUserCredential().getLoginName();
            if (roles == null) {
               logger.log(Level.WARNING, "In-sufficient privilege. No roles assigned for this user {0}", principalname);
               String message = "User : " + principalname + " do not have permission to access table. Access Denied. No roles assigned for the user";
               throw new AuthorizationException(message);
            } else {
               tables = getToBeAuthorizedTables(tables, roles, "U");
               if (tables != null && tables.size() != 0) {
                  logger.log(Level.FINE, " The following set of tables requires Authorization based scoping {0} ", tables);
                  DataObject tabPermission = getTablePermission(roles, "U");
                  HashMap tableaccessSPI = getTableAccessSPIs();

                  for (int rNo = 0; rNo < roles.size(); rNo++) {
                     List perm = getTablePermission((String)roles.get(rNo), "U", tabPermission);
                     if (perm != null && perm.size() != 0) {
                        for (int pNo = 0; pNo < perm.size(); pNo++) {
                           Row perm_row = (Row)perm.get(pNo);
                           Object permissionId = perm_row.get("PERMISSION_ID");
                           if (checkForUpdateColumns((Long)permissionId, dao, tabPermission, tableaccessSPI)) {
                              logger.log(Level.FINEST, "update column checks completed");
                              return;
                           }
                        }
                     }
                  }

                  logger.log(
                     Level.WARNING,
                     " Update Columns does not pass the criteria check : Operation not allowed : Authorization Exception {0}",
                     AuthUtil.getUserCredential().getLoginName()
                  );
                  String message = "Update Columns does not pass the criteria check : Operation not allowed for the user "
                     + AuthUtil.getUserCredential().getLoginName();
                  throw new AuthorizationException(message);
               } else {
                  logger.log(Level.FINE, "authorization check succeeded without any scoping");
               }
            }
         }
      }
   }

   public static List getEditableElements(List doList) throws DataAccessException, RemoteException {
      logger.log(Level.FINE, " Retrieving Permitted DO for Update operation ");
      List toReturn = new ArrayList();

      for (DataObject dao : doList) {
         try {
            checkPermission(dao, "U");
            toReturn.add(dao);
            logger.log(Level.FINE, " DO satisfies the update permission added to the list ");
         } catch (Exception var4) {
            logger.log(Level.FINE, " Got Exception while checking for update permission. DataObject Not authorized for updation ", (Throwable)var4);
         }
      }

      return toReturn;
   }

   public static List getAccessibleElements(List doList) throws DataAccessException, RemoteException {
      logger.log(Level.FINE, " Retrieving Permitted DO for Read operation");
      List toReturn = new ArrayList();
      Iterator it = doList.iterator();
      HashMap tableaccessSPI = getTableAccessSPIs();

      while (it.hasNext()) {
         try {
            DataObject dao = (DataObject)it.next();
            checkDOForRead(dao, tableaccessSPI);
            toReturn.add(dao);
            logger.log(Level.FINE, " DO satisfies the read permission added to the list ");
         } catch (Exception var5) {
            logger.log(Level.FINE, " Got Exception while checking for read permission not added to return list ", (Throwable)var5);
         }
      }

      return toReturn;
   }

   private static void checkDOForRead(DataObject dao, HashMap tableaccessSPI) throws DataAccessException, RemoteException {
      logger.log(Level.FINE, " Retrieving Permitted DOs for Read operation for permission");
      if (isFGARequired()) {
         List tables = dao.getTableNames();
         if (tables.size() == 0) {
            logger.log(Level.FINER, "list of tables obtained from DO is empty. hence return");
         } else {
            List roles = getAuthorizedRoles();
            if (roles == null) {
               String message = "No roles assigned for this user " + AuthUtil.getUserCredential().getLoginName();
               throw new AuthorizationException(message);
            } else {
               tables = getToBeAuthorizedTables(tables, roles, "R");
               if (tables != null && tables.size() != 0) {
                  logger.log(Level.FINEST, " The following set of tables requires Authorization based scoping {0}", tables);
                  SelectQuery toReturn = null;
                  DataObject tabPermission = getTablePermission(roles, "R");

                  for (int rNo = 0; rNo < roles.size(); rNo++) {
                     List permList = getTablePermission((String)roles.get(rNo), "R", tabPermission);
                     if (permList != null) {
                        Row perm = (Row)permList.get(0);
                        Object permissionId = perm.get("PERMISSION_ID");
                        List impliedTables = getImpliedTables((Long)permissionId, tabPermission);
                        impliedTables.add(perm.get("TABLE_NAME"));
                        if (!impliedTables.containsAll(tables)) {
                           logger.log(
                              Level.FINEST,
                              " All tables were not present in permission list not considering the permission for authorization{0} required {1} available :{2}",
                              new Object[]{(String)roles.get(rNo), tables, impliedTables}
                           );
                        } else if (toReturn == null) {
                           toReturn = getSQ(permissionId, null, null, "R", tabPermission, tableaccessSPI);
                        } else {
                           SelectQuery tempSQ = getSQ(permissionId, null, null, "R", tabPermission, tableaccessSPI);
                           Criteria tempCriteria = toReturn.getCriteria();
                           toReturn.setCriteria(tempCriteria.or(tempSQ.getCriteria()));
                           toReturn.getJoins().removeAll(tempSQ.getJoins());
                           toReturn.getJoins().addAll(tempSQ.getJoins());
                        }
                     }
                  }

                  if (toReturn == null) {
                     String message = "In-sufficient privilege for user " + AuthUtil.getUserCredential().getLoginName() + " for operation Read";
                     throw new AuthorizationException(message);
                  } else {
                     Iterator it = tables.iterator();
                     String tableName = null;
                     String baseTable = null;
                     int prevCount = 10000;
                     int currentCount = 0;
                     int rowCount = 0;

                     while (it.hasNext()) {
                        tableName = (String)it.next();
                        toReturn.addSelectColumn(Column.getColumn(tableName, "*"));
                        logger.log(Level.FINEST, "Adding Select Column = {0}", Column.getColumn(tableName, "*"));
                        currentCount = AuthorizationUtil.getCount(dao.getRows(tableName));
                        rowCount += currentCount;
                        if (currentCount < prevCount) {
                           prevCount = currentCount;
                           baseTable = tableName;
                        }
                     }

                     logger.log(Level.FINEST, " Base Table Name is  = {0}", baseTable);
                     List pks = null;

                     try {
                        pks = MetaDataUtil.getTableDefinitionByName(baseTable).getPrimaryKey().getColumnList();
                     } catch (MetaDataException var18) {
                        logger.log(Level.FINEST, " Exception ", (Throwable)var18);
                     }

                     it = dao.getRows(baseTable);
                     Criteria inCriteria = null;

                     while (it.hasNext()) {
                        Row row = (Row)it.next();
                        Criteria pkCriteria = null;
                        String pkCol = null;
                        logger.log(Level.FINEST, " Looping Base Table instances for Inclause Criteria {0}", new Integer(pks.size()));

                        for (int i = 0; i < pks.size(); i++) {
                           pkCol = (String)pks.get(i);
                           if (pkCriteria == null) {
                              pkCriteria = new Criteria(Column.getColumn(baseTable, pkCol), row.get(pkCol), 0);
                           } else {
                              pkCriteria = pkCriteria.and(new Criteria(Column.getColumn(baseTable, pkCol), row.get(pkCol), 0));
                           }
                        }

                        logger.log(Level.FINEST, " In Clause Criteria is {0}", inCriteria);
                        if (inCriteria == null) {
                           inCriteria = pkCriteria;
                        } else {
                           inCriteria = inCriteria.or(pkCriteria);
                        }
                     }

                     logger.log(Level.FINEST, " Final InClause Criteria is {0}", inCriteria);
                     Criteria temp = toReturn.getCriteria();
                     logger.log(Level.FINEST, " Criteria in constructed query is {0}", temp);
                     if (temp != null) {
                        if (inCriteria != null) {
                           toReturn.setCriteria(temp.and(inCriteria));
                        } else {
                           toReturn.setCriteria(temp);
                        }
                     } else {
                        toReturn.setCriteria(inCriteria);
                     }

                     logger.log(Level.FINEST, "Final query executed is  {0}", toReturn);
                     DataObject authResult = DataAccess.get(toReturn);
                     it = tables.iterator();
                     int authorizedCount = 0;

                     while (it.hasNext()) {
                        tableName = (String)it.next();
                        authorizedCount += AuthorizationUtil.getCount(authResult.getRows(tableName));
                     }

                     logger.log(
                        Level.FINE,
                        " Final result is Authorized Count  {0} Incomming Row count is {1}",
                        new Object[]{new Integer(authorizedCount), new Integer(rowCount)}
                     );
                     if (authorizedCount < rowCount) {
                        logger.log(
                           Level.FINEST,
                           " In-sufficient privilege for user for Read operation, permitted do is {0} requested do {1}",
                           new Object[]{authResult, dao}
                        );
                        String message = "In-sufficient privilege for user to perform Read operation " + AuthUtil.getUserCredential().getLoginName();
                        throw new AuthorizationException(message);
                     }
                  }
               } else {
                  logger.log(Level.FINEST, "All tables in query are accessed through trusted principal of the module: hence no authorization required !");
               }
            }
         }
      }
   }

   public static void scopeSelectQuery(SelectQuery sq) throws DataAccessException, RemoteException {
      checkPermission(sq, null, null, "R");
   }

   public static SelectQuery getScopeQueryForDO(OperationInfo oi, String type) throws DataAccessException, RemoteException {
      List tables = oi.getTableNames();
      DataObject dao = oi.getDataObject();
      return checkPermission(null, dao, tables, type);
   }

   public static void authorizeDeleteOperation(List tables, SelectQuery sq) throws DataAccessException, RemoteException {
      List tableNames = new ArrayList();
      if (tables != null) {
         int size = tables.size();

         for (int i = 0; i < size; i++) {
            tableNames.add(((Table)tables.get(i)).getTableName());
         }
      }

      SelectQuery scopedQuery = checkPermission(null, null, tableNames, "D");
      logger.log(Level.FINE, "scoped query obtained from policy for tableNames : {0} for type : D is : {1}", new Object[]{tableNames, scopedQuery});
      if (scopedQuery != null) {
         Criteria incomingCriteria = sq.getCriteria();
         Criteria scopedCriteria = scopedQuery.getCriteria();
         logger.log(
            Level.FINE, "Criteria obtained from incoming select query is : {0} and from scoped query is : {1}", new Object[]{incomingCriteria, scopedCriteria}
         );
         if (incomingCriteria != null) {
            if (scopedCriteria != null) {
               scopedQuery.setCriteria(incomingCriteria.and(scopedCriteria));
            } else {
               scopedQuery.setCriteria(incomingCriteria);
            }
         } else if (scopedCriteria != null) {
            scopedQuery.setCriteria(scopedCriteria);
         }

         logger.log(Level.FINE, "final scoped query is : {0}", scopedQuery);
         int total = 0;
         int scopedTotal = 0;
         SelectQuery sqForCount = AuthorizationUtil.getSelectQueryForTotal(sq);
         SelectQuery scopedSqForCount = AuthorizationUtil.getSelectQueryForTotal(scopedQuery);
         logger.log(Level.FINE, "BulkDelete Select Query for Count is = {0}", sqForCount);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         Connection conn = null;
         DataSet ds = null;
         DataSet scopedDs = null;

         try {
            conn = relationalAPI.getConnection();
            logger.log(Level.FINEST, "conn : {0}", conn);
            ds = relationalAPI.executeQuery(sqForCount, conn);

            while (ds.next()) {
               total = ds.getInt(1);
               logger.log(Level.FINER, "Total count : {0}", new Integer(total));
            }

            logger.log(Level.FINEST, " Scoped SQL for count : {0}", relationalAPI.getSelectSQL(scopedSqForCount));
            scopedDs = relationalAPI.executeQuery(scopedSqForCount, conn);

            while (scopedDs.next()) {
               scopedTotal = scopedDs.getInt(1);
               logger.log(Level.FINER, "Scoped Total count : {0}", new Integer(scopedTotal));
            }

            if (total > scopedTotal) {
               logger.log(
                  Level.WARNING,
                  "User : {0} not permitted to access the following tables : {1}",
                  new Object[]{AuthUtil.getUserCredential().getLoginName(), tables}
               );
               String message = "Access Denied for user : " + AuthUtil.getUserCredential().getLoginName();
               throw new AuthorizationException(message);
            }
         } catch (QueryConstructionException var30) {
            String message = " Exception occured during QueryConstruction, Query is \" " + sqForCount + " \" " + var30;
            throw new AuthorizationException(message);
         } catch (SQLException var31) {
            String messagex = "Exception occured when executing query, Query is \" " + sqForCount + " \" " + var31;
            throw new AuthorizationException(messagex);
         } finally {
            if (ds != null) {
               try {
                  ds.close();
               } catch (SQLException var29) {
                  logger.log(Level.SEVERE, "Exception when cleaning up resources : {0}", (Throwable)var29);
               }
            }

            if (scopedDs != null) {
               try {
                  scopedDs.close();
               } catch (SQLException var28) {
                  logger.log(Level.SEVERE, "Exception when cleaning up resources : {0}", (Throwable)var28);
               }
            }

            if (conn != null) {
               try {
                  conn.close();
               } catch (SQLException var27) {
                  logger.log(Level.SEVERE, "Exception when cleaning up resources : {0}", (Throwable)var27);
               }
            }
         }
      }
   }

   public static void checkPermission(DataObject dao, String type) throws DataAccessException, RemoteException {
      checkPermission(null, dao, null, type);
   }

   private static SelectQuery checkPermission(SelectQuery inSq, DataObject dao, List tableList, String type) throws DataAccessException, RemoteException {
      logger.log(
         Level.FINE,
         "check permission called for type : {0} \nwith DO : {1}, \nSelect Query : {2} and \ntableList : {3}",
         new Object[]{type, dao, inSq, tableList}
      );
      if (!isFGARequired()) {
         return null;
      } else {
         List roles = getAuthorizedRoles();
         String principalname = AuthUtil.getUserCredential().getLoginName();
         if (roles == null) {
            logger.log(Level.WARNING, "User : {0} do not have permission to access table. Access Denied. No roles assigned for the user", principalname);
            String message = "User : " + principalname + " do not have permission to access table. Access Denied. No roles assigned for the user";
            throw new AuthorizationException(message);
         } else {
            SelectQuery toReturn = null;
            List tables = new ArrayList();
            if (type.equals("R")) {
               if (inSq == null) {
                  return null;
               }

               for (Table table : inSq.getTableList()) {
                  if (!tables.contains(table.getTableName())) {
                     tables.add(table.getTableName());
                  }
               }
            } else if (type.equals("U")) {
               if (dao != null) {
                  List operations = dao.getOperations();
                  if (operations != null) {
                     int operationSize = operations.size();
                     ActionInfo actionPerf = null;

                     for (int i = 0; i < operationSize; i++) {
                        actionPerf = (ActionInfo)operations.get(i);
                        tables.add(actionPerf.getValue().getOriginalTableName());
                     }
                  }
               }
            } else if (tableList != null && dao == null) {
               Iterator tIt = tableList.iterator();

               while (tIt.hasNext()) {
                  tables.add((String)tIt.next());
               }
            } else if (tableList != null) {
               tables = tableList;
            } else {
               for (String tablex : dao.getTableNames()) {
                  tables.add(tablex);
               }
            }

            logger.log(Level.FINER, "list of tables to be authorized : {0}", tables);
            tables = getToBeAuthorizedTables(tables, roles, type);
            if (tables != null && tables.size() != 0) {
               logger.log(Level.FINER, "table list that require scoping are : {0}", tables);
               DataObject tabPermission = getTablePermission(roles, type);

               for (int rNo = 0; rNo < roles.size(); rNo++) {
                  SelectQuery roleSQ = null;
                  List permList = getTablePermission((String)roles.get(rNo), type, tabPermission);
                  if (permList != null && permList.size() != 0) {
                     logger.log(Level.FINER, "table permission list obtained for role : {0} are : {1}", new Object[]{roles.get(rNo), permList});

                     for (int pNo = 0; pNo < permList.size(); pNo++) {
                        Row perm = (Row)permList.get(pNo);
                        Object permissionId = perm.get("PERMISSION_ID");
                        if (type.equals("R")) {
                           try {
                              inSq = checkForReadColumns((Long)permissionId, inSq, tabPermission);
                           } catch (QueryConstructionException var22) {
                              logger.log(Level.SEVERE, " Exception while scoping select query for read permission ", (Throwable)var22);
                           }
                        }

                        List impliedTables = getImpliedTables((Long)permissionId, tabPermission);
                        impliedTables.add(perm.get("TABLE_NAME"));
                        if (!impliedTables.containsAll(tables)) {
                           logger.log(
                              Level.FINEST,
                              "skip permission : {0} as all required tables were not present. req list [ {1} ], present list [ {2}]",
                              new Object[]{permissionId, tables, impliedTables}
                           );
                        } else {
                           logger.log(Level.FINER, "permission : {0} satisfies the required table list [ {1}]", new Object[]{permissionId, tables});
                           HashMap tableaccessSPI = getTableAccessSPIs();
                           if (roleSQ == null) {
                              if (type.equals("R")) {
                                 roleSQ = getSQ(permissionId, inSq, tables, "R", tabPermission, tableaccessSPI);
                              } else {
                                 roleSQ = getSQ(permissionId, inSq, tables, "CUD", tabPermission, tableaccessSPI);
                              }
                           } else {
                              SelectQuery tempSQ;
                              if (type.equals("R")) {
                                 tempSQ = getSQ(permissionId, inSq, tables, "R", tabPermission, tableaccessSPI);
                              } else {
                                 tempSQ = getSQ(permissionId, inSq, tables, "CUD", tabPermission, tableaccessSPI);
                              }

                              if (tempSQ != null) {
                                 Criteria tempCriteria = tempSQ.getCriteria();
                                 if (tempCriteria != null) {
                                    logger.log(Level.FINEST, " Select Queries before merging criteria {0} Next : \n {1}", new Object[]{roleSQ, tempSQ});
                                    if (roleSQ.getCriteria() != null) {
                                       roleSQ.setCriteria(tempCriteria.and(roleSQ.getCriteria()));
                                    } else {
                                       roleSQ.setCriteria(tempCriteria);
                                    }

                                    logger.log(Level.FINEST, " Select Queries after merging criteria {0} ", roleSQ);
                                 }

                                 logger.log(Level.FINEST, " Select Queries before merging Joins {0} Next : \n {1}", new Object[]{roleSQ, tempSQ});
                                 List sqJoins = roleSQ.getJoins();
                                 sqJoins.removeAll(tempSQ.getJoins());
                                 sqJoins.addAll(tempSQ.getJoins());
                                 constructJoins(roleSQ, sqJoins);
                                 logger.log(Level.FINEST, " Select Queries after merging Joins {0}", roleSQ);
                              }
                           }
                        }
                     }

                     if (toReturn == null) {
                        toReturn = roleSQ;
                     } else if (roleSQ != null) {
                        Criteria tempCriteria = roleSQ.getCriteria();
                        if (tempCriteria != null) {
                           logger.log(Level.FINEST, " Select Queries before merging criteria {0} Next : \n {1}", new Object[]{toReturn, roleSQ});
                           if (toReturn.getCriteria() != null) {
                              toReturn.setCriteria(tempCriteria.or(toReturn.getCriteria()));
                           } else {
                              toReturn.setCriteria(tempCriteria);
                           }

                           logger.log(Level.FINEST, " Select Queries after merging criteria {0}", toReturn);
                        }

                        logger.log(Level.FINEST, " Select Queries before merging Joins {0} Next : \n {1}", new Object[]{toReturn, roleSQ});
                        List sqJoins = toReturn.getJoins();
                        sqJoins.removeAll(roleSQ.getJoins());
                        sqJoins.addAll(roleSQ.getJoins());
                        constructJoins(toReturn, sqJoins);
                        logger.log(Level.FINEST, " Select Queries after merging Joins {0}", toReturn);
                     }
                  } else {
                     logger.log(Level.FINER, "skip role : {0} as it has no table permissions", roles.get(rNo));
                  }
               }

               if (toReturn == null) {
                  logger.log(Level.FINER, "select query to return is null after checking all roles, authorization failed");
                  logger.log(
                     Level.WARNING,
                     " In-sufficient privilege for user {0} to perform operation type ({1}) on tables {2}",
                     new Object[]{principalname, type, tables}
                  );
                  String message = "In-sufficient privilege for user " + principalname + " to perform the operation";
                  throw new AuthorizationException(message);
               } else if (type.equals("R")) {
                  Criteria temp = inSq.getCriteria();
                  HashMap map = AuthorizationUtil.getTableAliasForSQ(inSq);
                  Criteria criteriaConst = toReturn.getCriteria();
                  criteriaConst = modifyCriteriaWithTableAlias(criteriaConst, map, String.valueOf(aliasCount));
                  if (temp != null) {
                     if (criteriaConst != null) {
                        inSq.setCriteria(temp.and(criteriaConst));
                     } else {
                        inSq.setCriteria(temp);
                     }
                  } else {
                     inSq.setCriteria(criteriaConst);
                  }

                  logger.log(Level.FINEST, " Joins Constructed {0} Incomming Joins {1}", new Object[]{toReturn.getJoins(), inSq.getJoins()});
                  toReturn.getJoins().removeAll(inSq.getJoins());
                  List joinList = AuthorizationUtil.trimJoins(inSq, toReturn.getJoins());
                  joinList = modifyJoinsForAlias(toReturn.getJoins(), map, String.valueOf(aliasCount));
                  constructJoins(inSq, joinList);
                  logger.log(Level.FINEST, "selectQuery after scoping is : {0}", inSq);
                  aliasCount++;
                  return null;
               } else if (tableList != null && dao == null) {
                  return toReturn;
               } else {
                  Iterator it = tables.iterator();
                  String tableName = null;
                  String baseTable = null;
                  int prevCount = 10000;
                  int currentCount = 0;
                  int rowCount = 0;

                  while (it.hasNext()) {
                     tableName = (String)it.next();
                     toReturn.addSelectColumn(Column.getColumn(tableName, "*"));
                     logger.log(Level.FINEST, "Adding Select Column = {0}", Column.getColumn(tableName, "*"));
                     currentCount = AuthorizationUtil.getCount(dao.getRows(tableName));
                     rowCount += currentCount;
                     if (currentCount < prevCount) {
                        prevCount = currentCount;
                        baseTable = tableName;
                     }
                  }

                  if (type.equals("D")) {
                     logger.log(Level.FINE, " Select Query returned for Delete operation is {0} ", toReturn);
                     return toReturn;
                  } else {
                     logger.log(Level.FINE, "Scoped selecy query to be executed to get authorizedCount = {0}", toReturn);
                     logger.log(Level.FINEST, "base table name is  = {0}", baseTable);
                     List pks = null;

                     try {
                        pks = MetaDataUtil.getTableDefinitionByName(baseTable).getPrimaryKey().getColumnList();
                     } catch (MetaDataException var21) {
                        logger.log(Level.FINE, " Exception while getting TableDefinition ", (Throwable)var21);
                     }

                     it = dao.getRows(baseTable);
                     Criteria inCriteria = null;

                     while (it.hasNext()) {
                        Row row = (Row)it.next();
                        Criteria pkCriteria = null;
                        String pkCol = null;
                        logger.log(Level.FINEST, " Looping Base Table instances for Inclause Criteria {0}", new Integer(pks.size()));

                        for (int i = 0; i < pks.size(); i++) {
                           pkCol = (String)pks.get(i);
                           if (pkCriteria == null) {
                              pkCriteria = new Criteria(Column.getColumn(baseTable, pkCol), row.get(pkCol), 0);
                           } else {
                              pkCriteria = pkCriteria.and(new Criteria(Column.getColumn(baseTable, pkCol), row.get(pkCol), 0));
                           }
                        }

                        if (inCriteria == null) {
                           inCriteria = pkCriteria;
                        } else {
                           inCriteria = inCriteria.or(pkCriteria);
                        }
                     }

                     logger.log(Level.FINER, "Final InClause Criteria is {0}", inCriteria);
                     Criteria temp = toReturn.getCriteria();
                     logger.log(Level.FINEST, " Criteria in constructed query is {0}", temp);
                     if (temp != null) {
                        if (inCriteria != null) {
                           toReturn.setCriteria(temp.and(inCriteria));
                        } else {
                           toReturn.setCriteria(temp);
                        }
                     } else {
                        toReturn.setCriteria(inCriteria);
                     }

                     logger.log(Level.FINE, "scoped query to be executed for update is : {0}", toReturn);
                     DataObject authResult = DataAccess.get(toReturn);
                     logger.log(Level.FINE, "result obtained after executing scoped query : {0} is {1}", new Object[]{toReturn, authResult});
                     it = tables.iterator();
                     int authorizedCount = 0;

                     while (it.hasNext()) {
                        tableName = (String)it.next();
                        authorizedCount += AuthorizationUtil.getCount(authResult.getRows(tableName));
                     }

                     logger.log(
                        Level.FINE,
                        "number of rows in incomming DO = {0} & authorized DO = {1}",
                        new Object[]{new Integer(rowCount), new Integer(authorizedCount)}
                     );
                     if (authorizedCount < rowCount) {
                        logger.log(Level.FINER, "number of rows in incomming DO is greater than number of rows in authorized DO, hence deny access");
                        logger.log(
                           Level.FINEST,
                           " In-sufficient privilege for user : {0} to perform operation type ({1}) on DO, permitted DO is {2} requested do {3}",
                           new Object[]{AuthUtil.getUserCredential().getLoginName(), type, authResult, dao}
                        );
                        String message = "In-sufficient privilege for user " + AuthUtil.getUserCredential().getLoginName() + " to perform this operation";
                        throw new AuthorizationException(message);
                     } else {
                        logger.log(Level.FINER, "number of rows in incomming DO satisfied by the authorized DO. authorization cleared");
                        return null;
                     }
                  }
               }
            } else {
               logger.log(Level.FINER, "authorization check succeeded without any scoping");
               return null;
            }
         }
      }
   }

   private static List getToBeAuthorizedTables(List tableNames, List roleList, String accessType) throws DataAccessException, RemoteException {
      logger.log(
         Level.FINER,
         "filtering tobe authorized tables list based on simple tablePermissions for tables : {0}, roles : {1}, for accessType {2}",
         new Object[]{tableNames, roleList, accessType}
      );

      try {
         for (DataObject daO : getsimpleTablePermission(roleList, accessType)) {
            Iterator tps = daO.getRows("AaaTablePermission");

            while (tps.hasNext()) {
               Row r = (Row)tps.next();
               String tName = (String)r.get("TABLE_NAME");
               String aType = (String)r.get("ACCESS_TYPE");
               if (tName.equals("*") && aType.indexOf(accessType) >= 0) {
                  Long permId = (Long)r.get("PERMISSION_ID");
                  Row permRow = new Row("AaaPermission");
                  permRow.set("PERMISSION_ID", permId);
                  permRow = daO.getFirstRow("AaaPermission", permRow);
                  Row serviceRow = new Row("AaaService");
                  serviceRow.set("SERVICE_ID", permRow.get("SERVICE_ID"));
                  serviceRow = daO.getFirstRow("AaaService", serviceRow);
                  String serviceName = (String)serviceRow.get("NAME");
                  logger.log(Level.FINEST, "service : {0} obtained for permission id : {1}", new Object[]{serviceName, permId});
                  if (serviceName == null) {
                     logger.log(Level.SEVERE, "service name obtained for permissionid : {0} is null", permId);
                     serviceName = "";
                  }

                  if (serviceName.equals("System")) {
                     logger.log(Level.FINER, "tobe authorized tables emptied as permission with * obtained for service System");
                     return null;
                  }

                  filterServiceSpecificTables(serviceName, tableNames);
                  logger.log(Level.FINER, "tables belonging to service : {0} removed from tobe authorized tablelist", serviceName);
               } else if (aType.indexOf(accessType) >= 0 && tableNames.contains(tName)) {
                  logger.log(Level.FINE, "table [{0}] satisfied by simple table permission : {1}", new Object[]{tName, r.get("PERMISSION_ID")});
                  tableNames.remove(tName);
               }
            }
         }
      } catch (DataAccessException var13) {
         logger.log(Level.FINEST, "DataAccessException caught while getting tobe Authorized tables : {0}", (Throwable)var13);
      }

      String[] tNames = tableNames.toArray(new String[0]);
      int tablesLength = tNames.length;
      List toReturn = new ArrayList();
      String tableName = null;

      for (int i = 0; i < tablesLength; i++) {
         tableName = tNames[i];
         if (!isTrustedRoleRequestForFGA(tableName, roleList)) {
            toReturn.add(tableName);
         }
      }

      logger.log(Level.FINEST, "About to return the table list : {0}", toReturn);
      return toReturn;
   }

   private static void filterServiceSpecificTables(String serviceName, List tableNames) throws DataAccessException {
      logger.log(Level.FINEST, "filterServiceSpecific tables invoked for service : {0} with tables : {1}", new Object[]{serviceName, tableNames});
      Iterator moduleItr = AuthorizationUtil.getModulesForService(serviceName);
      String module = null;
      List moduleList = new ArrayList();

      while (moduleItr.hasNext()) {
         module = (String)((Row)moduleItr.next()).get("MODULENAME");
         moduleList.add(module);
      }

      if (serviceName.equals("ServerContainer")) {
         moduleList.add("DeploymentManager");
         moduleList.add("Persistence");
      }

      logger.log(Level.FINEST, "list of modules obtained for service : {0} are : {1}", new Object[]{serviceName, moduleList});
      int totalModules = moduleList.size();

      for (int i = 0; i < totalModules; i++) {
         module = (String)moduleList.get(i);
         List tableList = AuthorizationUtil.getTablesForModule(module);
         logger.log(Level.FINEST, "tables belonging to module : {0} are : {1}", new Object[]{module, tableList});
         tableNames.removeAll(tableList);
         logger.log(Level.FINEST, "tables belonging to module : {0} removed from tobe authorized list : {1}", new Object[]{module, tableNames});
      }
   }

   private static SelectQuery checkForReadColumns(Long permissionId, SelectQuery query, DataObject tabPermission) throws DataAccessException, RemoteException, QueryConstructionException {
      SelectQuery squery = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery(query);
      List columnList = squery.getSelectColumns();
      List permittedColumns = new ArrayList();
      Column col = Column.getColumn("AaaTableReadPermission", "PERMISSION_ID");
      col.setType(-5);
      Criteria criteria = new Criteria(col, permissionId, 0);
      Iterator it = tabPermission.getRows("AaaTableReadPermission", criteria);
      if (it != null && it.hasNext()) {
         while (it.hasNext()) {
            Row readColumn = (Row)it.next();
            permittedColumns.add(Column.getColumn((String)readColumn.get("TABLE_NAME"), (String)readColumn.get("COLUMN_NAME")));
         }

         for (int i = 0; i < columnList.size(); i++) {
            Column selectColumn = (Column)columnList.get(i);
            if (!permittedColumns.contains(selectColumn)) {
               squery.removeSelectColumn(selectColumn);
            }
         }

         return squery;
      } else {
         logger.log(Level.FINEST, "tableReadPermission not defined for permissionid {0}, hence ignored", permissionId);
         return squery;
      }
   }

   private static boolean checkForUpdateColumns(Long permissionId, DataObject dao, DataObject tabPermission, HashMap tableaccessSPI) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "checking the update columns for permission {0} against DO {1}", new Object[]{permissionId, dao});
      Column col = Column.getColumn("AaaTableUpdatePermission", "PERMISSION_ID");
      col.setType(-5);
      Criteria updateCriteria = new Criteria(col, permissionId, 0);
      Iterator it = tabPermission.getRows("AaaTableUpdatePermission", updateCriteria);
      String columnName = null;
      String modName = getModuleNameForPermissionId(permissionId);
      String tableName = null;
      Criteria criteria = null;

      while (it.hasNext()) {
         Row updateColumn = (Row)it.next();
         logger.log(Level.FINEST, " Looping columns for permission {0}", updateColumn);
         columnName = (String)updateColumn.get("COLUMN_NAME");
         tableName = (String)updateColumn.get("TABLE_NAME");
         String criteriaString = (String)updateColumn.get("UPDATE_CRITERIA");
         if (criteriaString != null) {
            if (criteriaString.indexOf("$") != -1) {
               criteria = substituteDollarVariables(criteriaString, tableName, modName);
            } else {
               criteria = new Criteria(criteriaString);
            }

            if (criteria != null) {
               criteria = QueryUtil.syncForDataType(criteria);
               logger.log(Level.FINE, " Criteria constructed for Update Column check is  {0}", criteria);
               List aiList = dao.getOperations();
               logger.log(Level.FINE, " Action Info List is {0}", aiList);

               for (ActionInfo ai : aiList) {
                  Row row = ai.getValue();
                  logger.log(
                     Level.FINEST,
                     " Looping Action Info rows {0} Action Info is {1} Action Info Original Values is {2}",
                     new Object[]{row, ai, row.getOriginalValues()}
                  );
                  if (!tableName.equals(row.getTableName())) {
                     logger.log(Level.FINEST, " Table Name not matches {0} ActionInfo table name is {1}", new Object[]{tableName, row.getTableName()});
                  } else {
                     Map value = AuthorizationUtil.getRowAsMap(row);
                     Column updateCol = Column.getColumn(tableName, columnName);
                     logger.log(Level.FINEST, " Looping update columns for matches {0} Hash Map {1}", new Object[]{updateCol, value});
                     if (!updateCriteriaCheckRequired(row, columnName)) {
                        logger.log(Level.FINE, " Update criteria need not be applied for this column ");
                     } else {
                        if (!criteria.matches(value)) {
                           logger.log(Level.FINEST, " Update criteria Does not Matches ");
                           return false;
                        }

                        logger.log(Level.FINE, " Update criteria Matches ");
                        value.remove(columnName);
                     }
                  }
               }
            }
         }
      }

      logger.log(Level.FINE, "checkForUpdateColumns succeeded");
      return true;
   }

   private static boolean updateCriteriaCheckRequired(Row tableInstance, String colName) {
      logger.log(Level.FINEST, " Update criteria check to be applied for this column {0} column {1}", new Object[]{tableInstance, colName});
      logger.log(
         Level.FINEST,
         " Update criteria Old Value : New Value is  {0} : {1} ",
         new Object[]{tableInstance.get(colName), tableInstance.getOriginalValue(colName)}
      );
      return tableInstance.get(colName) == null
         ? tableInstance.getOriginalValue(colName) == null
         : !tableInstance.get(colName).equals(tableInstance.getOriginalValue(colName));
   }

   private static boolean isTrustedRoleRequestForFGA(String tableName, List roleNames) {
      logger.log(Level.FINEST, " isTrustedRoleRequestForFGA - for table {0} with roles : {1}", new Object[]{tableName, roleNames});
      String trustedrole = (String)tableToTrustedRoleMap.get(tableName);
      logger.log(Level.FINEST, "trustedrole obtained for table is : {0}", trustedrole);
      if (trustedrole != null) {
         return roleNames.contains(trustedrole);
      } else {
         logger.log(Level.FINEST, "table : {0} not present in trusted role map. trying to fetch it from db", tableName);

         try {
            String modulename = MetaDataUtil.getModuleNameOfTable(tableName);
            if (modulename == null) {
               logger.log(Level.FINER, "modulename obtained for table : {0} is null, hence unknown. return true", tableName);
               return true;
            }

            if (!AuthorizationUtil.isAuthznReqForModule(modulename)) {
               logger.log(Level.FINER, "authorization not required for table : {0} of module : {1}", new Object[]{tableName, modulename});
               return true;
            }

            trustedrole = AuthorizationUtil.getTrustedRole(modulename);
            logger.log(Level.FINEST, "modulename and trusted role obtained are : {0}, {1}", new Object[]{modulename, trustedrole});
            if (trustedrole != null) {
               tableToTrustedRoleMap.put(tableName, trustedrole);
               return roleNames.contains(trustedrole);
            }
         } catch (Exception var4) {
            logger.log(Level.SEVERE, "Exception caught while validating for trustedrole request : ", (Throwable)var4);
         }

         return false;
      }
   }

   private static DataObject getTablePermission(List roles, String accessType) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "getTablePermission invoked");
      SelectQuery sq = getSQToFetchTablePermission(roles, accessType);
      DataObject dobj = BeanHelper.getCachedPersistenceBean().get(sq);
      logger.log(Level.FINEST, "tablePermission fetched for roleNames : {0} and access type : {1} is : {2}", new Object[]{roles, accessType, dobj});
      return dobj;
   }

   private static DataObject getmethodPermission() throws DataAccessException, RemoteException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaMethodPermission"));
      sq.addSelectColumn(Column.getColumn("AaaPermission", "*"));
      sq.addJoin(new Join("AaaMethodPermission", "AaaPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      DataObject methodPermission = BeanHelper.getCachedPersistenceBean().get(sq);
      sq = new SelectQueryImpl(Table.getTable("AaaMethodPermission"));
      sq.addSelectColumn(Column.getColumn("AaaMethodPermission", "*"));
      sq.addSelectColumn(Column.getColumn("AaaMethodParams", "*"));
      sq.addJoin(new Join("AaaMethodPermission", "AaaMethodParams", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      sq.addJoin(new Join("AaaMethodPermission", "AaaPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      methodPermission.merge(BeanHelper.getCachedPersistenceBean().get(sq));
      SelectQuery var3 = new SelectQueryImpl(Table.getTable("AaaMethodPermission"));
      var3.addSelectColumn(Column.getColumn("AaaAce", "*"));
      var3.addJoin(new Join("AaaMethodPermission", "AaaAce", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      var3.addJoin(new Join("AaaMethodPermission", "AaaPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      methodPermission.merge(BeanHelper.getCachedPersistenceBean().get(var3));
      logger.log(Level.FINE, " Method Permissions loadded is {0}", methodPermission);
      return methodPermission;
   }

   private static List getsimpleTablePermission(List roles, String accessType) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "getSimpleTablePermission invoked");
      List dObjList = new ArrayList();
      int size = roles == null ? 0 : roles.size();
      if (size != 0 && accessType != null) {
         String roleName = null;

         for (int i = 0; i < size; i++) {
            roleName = (String)roles.get(i);

            DataObject dobj;
            try {
               dobj = BeanHelper.getCachedPersistenceBean().get(getSQToFetchSimpleTablePermission(roleName, accessType));
            } catch (Exception var8) {
               throw new DataAccessException("Exception occurred while fetching simpletablePermisssions for role", var8);
            }

            if (!dobj.isEmpty()) {
               dObjList.add(dobj);
            }
         }

         return dObjList;
      } else {
         return dObjList;
      }
   }

   private static SelectQuery getSQToFetchSimpleTablePermission(String roleName, String accessType) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaRole"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addJoin(new Join("AaaRole", "AaaAce", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      sq.addJoin(new Join("AaaAce", "AaaPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 2));
      sq.addJoin(new Join("AaaPermission", "AaaTablePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 2));
      sq.addJoin(new Join("AaaPermission", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      sq.addJoin(new Join("AaaTablePermission", "AaaImpliedPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      sq.addJoin(new Join("AaaTablePermission", "AaaTableReadPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      sq.addJoin(new Join("AaaTablePermission", "AaaTableUpdatePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("AaaTablePermission", "CRITERIA"), null, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaTableReadPermission", "PERMISSION_ID"), null, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaTableUpdatePermission", "PERMISSION_ID"), null, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaImpliedPermission", "PERMISSION_ID"), null, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaTablePermission", "ACCESS_TYPE"), "*" + accessType + "*", 2));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaRole", "NAME"), roleName, 0));
      ArrayList shortCol = new ArrayList();
      shortCol.add(new SortColumn(Column.getColumn("AaaRole", "ROLE_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaAce", "ROLE_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaPermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaImpliedPermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaTableReadPermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaTableUpdatePermission", "PERMISSION_ID"), true));
      sq.addSortColumns(shortCol);
      sq.setCriteria(criteria);
      return sq;
   }

   private static SelectQuery getSQToFetchTablePermission(List roles, String accessType) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaRole"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addJoin(new Join("AaaRole", "AaaAce", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      sq.addJoin(new Join("AaaAce", "AaaPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 2));
      sq.addJoin(new Join("AaaPermission", "AaaTablePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 2));
      sq.addJoin(new Join("AaaTablePermission", "AaaImpliedPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      sq.addJoin(
         new Join(
            "AaaImpliedPermission",
            "AaaImpliedTableColumn",
            new String[]{"PERMISSION_ID", "IMPLIED_TABLE_NAME"},
            new String[]{"PERMISSION_ID", "IMPLIED_TABLE_NAME"},
            1
         )
      );
      sq.addJoin(
         new Join(
            "AaaImpliedPermission",
            "AaaImpliedByTableColumn",
            new String[]{"PERMISSION_ID", "IMPLIED_TABLE_NAME"},
            new String[]{"PERMISSION_ID", "IMPLIED_TABLE_NAME"},
            1
         )
      );
      sq.addJoin(new Join("AaaTablePermission", "AaaTableUpdatePermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      sq.addJoin(new Join("AaaTablePermission", "AaaTableReadPermission", new String[]{"PERMISSION_ID"}, new String[]{"PERMISSION_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("AaaTablePermission", "ACCESS_TYPE"), "*" + accessType + "*", 2);
      criteria = criteria.and(Column.getColumn("AaaRole", "NAME"), roles.toArray(new String[0]), 8);
      ArrayList shortCol = new ArrayList();
      shortCol.add(new SortColumn(Column.getColumn("AaaRole", "ROLE_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaAce", "ROLE_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaPermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaTablePermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaImpliedPermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaImpliedByTableColumn", "IMPLIED_TABLE_NAME"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaTableUpdatePermission", "PERMISSION_ID"), true));
      shortCol.add(new SortColumn(Column.getColumn("AaaTableReadPermission", "PERMISSION_ID"), true));
      sq.addSortColumns(shortCol);
      sq.setCriteria(criteria);
      return sq;
   }

   public static void setEjbToModuleMap(HashMap map) {
      logger.log(Level.FINEST, "setEJBToModuleMap called with map : {0}", map);
      ejbToModuleMap = map;
   }

   public static void setFGAEnabled(boolean authorization) {
      logger.log(Level.FINE, "fine grained authorization flag set to {0}", new Boolean(authorization));
      fGAEnabled = authorization;
   }

   public static boolean getFGAEnabled() {
      return fGAEnabled;
   }

   public static void setCGAEnabled(boolean authorization) {
      logger.log(Level.FINE, "course grained authorization flag set to {0}", new Boolean(authorization));
      cGAEnabled = authorization;
   }

   public static boolean getCGAEnabled() {
      return cGAEnabled;
   }

   private static List getJoinsForTable(SelectQuery sq, List joins, String tablename) {
      List toReturn = new ArrayList();
      logger.log(Level.FINEST, " getJoinsForTable invoked with sq : {0}, join list : {1} and table : {2}", new Object[]{sq, joins, tablename});
      if (tablename == null) {
         return toReturn;
      } else {
         List tableList = sq.getTableList();
         String baseName = null;
         Join join = null;

         for (int i = 0; i < joins.size(); i++) {
            join = (Join)joins.get(i);
            String refTableAlias = join.getReferencedTableAlias();
            logger.log(Level.FINEST, "ref table alias obtained from join : {0}", refTableAlias);
            if (refTableAlias.equals(tablename)) {
               toReturn.add(join);
               baseName = join.getBaseTableAlias();
               break;
            }
         }

         if (baseName == null) {
            logger.log(Level.FINEST, "Unable to find Join for table Swapping.... {0}", tablename);
            List swJoins = swapJoins(joins);

            for (int ix = 0; ix < swJoins.size(); ix++) {
               join = (Join)swJoins.get(ix);
               if (join.getReferencedTableAlias().equals(tablename)) {
                  toReturn.add(join);
                  baseName = join.getBaseTableAlias();
                  break;
               }
            }

            if (baseName == null) {
               logger.log(Level.FINEST, "basetable name is still null, hence no join added to list");
            }
         }

         if (AuthorizationUtil.isTablePresentInList(tableList, baseName)) {
            return toReturn;
         } else {
            List tmpList = getJoinsForTable(sq, joins, baseName);
            toReturn.addAll(tmpList);
            return toReturn;
         }
      }
   }

   private static List getJoinsRequired(SelectQuery sq, List joins, Criteria criteria, String sqTableName, List doTableList, String type) {
      List toReturn = new ArrayList();
      logger.log(Level.FINEST, "getJoinsRequired invoked with criteria : {0}, Sq table : {1}, type : {2}", new Object[]{criteria, sqTableName, type});
      if (type.equals("R") && criteria == null) {
         return toReturn;
      } else {
         List criteriaList = AuthorizationUtil.getCriteriaAsList(criteria);
         logger.log(Level.FINEST, " Criteria list returned is {0}", criteriaList);
         List tableList = sq.getTableList();
         new ArrayList();

         for (int i = 0; i < criteriaList.size(); i++) {
            Column column = ((Criteria)criteriaList.get(i)).getColumn();
            String tableName = column.getTableAlias();
            if (!AuthorizationUtil.isTablePresentInList(tableList, tableName) && !AuthorizationUtil.isTablePresentInJoin(tableName, toReturn)) {
               List selectJoins = getJoinsForTable(sq, joins, tableName);
               logger.log(Level.FINEST, " Total Joins List returned for table {0} is {1}", new Object[]{tableName, selectJoins});
               toReturn.addAll(selectJoins);
            }
         }

         if (doTableList != null) {
            for (int ix = 0; ix < doTableList.size(); ix++) {
               String tableName = (String)doTableList.get(ix);
               if (!AuthorizationUtil.isTablePresentInList(tableList, tableName) && !AuthorizationUtil.isTablePresentInJoin(tableName, toReturn)) {
                  List var13 = getJoinsForTable(sq, joins, tableName);
                  logger.log(Level.FINEST, " Total Joins List returned for table {0} is {1}", new Object[]{tableName, var13});
                  toReturn.addAll(var13);
               }
            }
         }

         if (!AuthorizationUtil.isTablePresentInList(tableList, sqTableName)
            && !AuthorizationUtil.isTablePresentInJoin(sqTableName, toReturn)
            && sqTableName != null) {
            List var14 = getJoinsForTable(sq, joins, sqTableName);
            logger.log(Level.FINEST, " Total Joins List returned for table {0} is {1} ", new Object[]{sqTableName, var14});
            toReturn.addAll(var14);
         }

         logger.log(Level.FINER, "list of joins returned : {0} ", toReturn);
         return toReturn;
      }
   }

   private static List swapJoins(List joins) {
      List toReturn = new ArrayList();

      for (int i = 0; i < joins.size(); i++) {
         Join tmp = (Join)joins.get(i);
         int colNo = tmp.getNumberOfColumns();
         String[] baseColumns = new String[colNo];
         String[] referColumns = new String[colNo];

         for (int j = 0; j < colNo; j++) {
            baseColumns[j] = tmp.getBaseTableColumn(j);
            referColumns[j] = tmp.getReferencedTableColumn(j);
         }

         Join swapJoin = new Join(
            tmp.getReferencedTableName(),
            tmp.getBaseTableName(),
            referColumns,
            baseColumns,
            tmp.getReferencedTableAlias(),
            tmp.getBaseTableAlias(),
            tmp.getJoinType()
         );
         logger.log(Level.FINEST, " Adding Swapped join {0}", swapJoin);
         toReturn.add(swapJoin);
      }

      logger.log(Level.FINEST, " Returning Swapped Joins List {0}", toReturn);
      return toReturn;
   }

   private static void constructJoins(SelectQuery selectQuery, List joins) {
      int loopCnt = 0;
      logger.log(Level.FINEST, " Incomming Join List is {0} SelectQuery {1}", new Object[]{joins, selectQuery});
      String tableName = ((Table)selectQuery.getTableList().get(0)).getTableAlias();
      boolean inBaseList = false;
      if (joins != null && joins.size() != 0) {
         for (int i = 0; i < joins.size(); i++) {
            Join tmp = (Join)joins.get(i);
            if (tmp.getBaseTableAlias().equals(tableName)) {
               logger.log(Level.FINEST, " Basetable is in Joins Base List Proceeding ..... {0}", tableName);
               inBaseList = true;
               break;
            }
         }

         if (!inBaseList) {
            logger.log(Level.FINEST, " Basetable is not in Joins Base List swapping .... {0}", tableName);
            joins = swapJoins(joins);
         }

         while ((joins = addJoins(selectQuery, joins)).size() != 0) {
            if (++loopCnt > 100) {
               logger.log(Level.FINEST, " Loop Count Exceeds swapping ..... ");
               joins = swapJoins(joins);
               loopCnt = 0;
            }
         }
      }
   }

   private static List addJoins(SelectQuery selectQuery, List joins) {
      int join_length = joins.size();
      List addLater = new ArrayList();

      for (int i = 0; i < join_length; i++) {
         try {
            Join join = (Join)joins.get(i);
            if (checkPresenceOfJoin(selectQuery, join)) {
               logger.log(Level.FINEST, " Join already present in Select Query {0} Join is {1} Skipping ...", new Object[]{selectQuery, join});
            } else {
               logger.log(Level.FINEST, " Constructing Add Join for Select Query {0} Join is {1} ", new Object[]{selectQuery, join});
               selectQuery.addJoin(join);
            }
         } catch (IllegalArgumentException var6) {
            logger.log(Level.FINEST, " Adding Join Fails will be added later {0}", addLater);
            addLater.add(joins.get(i));
         }
      }

      return addLater;
   }

   private static boolean checkPresenceOfJoin(SelectQuery selectQuery, Join join) {
      List tableList = selectQuery.getTableList();
      return checkTable(tableList, join.getBaseTableAlias()) && checkTable(tableList, join.getReferencedTableAlias());
   }

   private static boolean checkTable(List tableList, String tableName) {
      logger.log(Level.FINEST, " checkTable for List  {0} and table {1}", new Object[]{tableList, tableName});
      int size = tableList.size();

      for (int i = 0; i < size; i++) {
         if (tableName.equals(((Table)tableList.get(i)).getTableAlias())) {
            return true;
         }
      }

      return false;
   }

   private static SelectQuery getSQ(
      Object permissionId, SelectQuery inSq, List doTableList, String accessType, DataObject tabPermission, HashMap tableaccessSPI
   ) throws DataAccessException, RemoteException {
      logger.log(Level.FINE, "get scoped query for permission id {0} invoked", permissionId);
      logger.log(Level.FINE, "get scoped query for tabpermission {0} ", tabPermission);
      SelectQuery sQ = null;
      Row permission = new Row("AaaTablePermission");
      permission.set("PERMISSION_ID", permissionId);
      permission = tabPermission.getFirstRow("AaaTablePermission", permission);
      Criteria baseCriteria = null;
      String criteria = (String)permission.get("CRITERIA");
      logger.log(Level.FINEST, "criteria obtained from base table permission is {0}", criteria);
      String tableName = (String)permission.get("TABLE_NAME");
      String modName = getModuleNameForPermissionId((Long)permissionId);
      if (criteria != null) {
         if (criteria.indexOf("$") != -1) {
            baseCriteria = substituteDollarVariables(criteria, tableName, modName);
         } else {
            baseCriteria = new Criteria(criteria);
         }
      }

      Column column = Column.getColumn("AaaImpliedPermission", "PERMISSION_ID");
      column.setType(-5);
      Criteria implied = new Criteria(column, permissionId, 0);
      Iterator it = tabPermission.getRows("AaaImpliedPermission", implied);

      while (it.hasNext()) {
         Row implRow = (Row)it.next();
         String impliedTableName = (String)implRow.get("IMPLIED_TABLE_NAME");
         String crit = (String)implRow.get("CRITERIA");
         logger.log(Level.FINEST, "criteria obtained from implied table permission is {0}", crit);
         if (crit != null) {
            Criteria impliedCriteria = null;
            if (crit.indexOf("$") != -1) {
               impliedCriteria = substituteDollarVariables(crit, impliedTableName, modName);
            } else {
               impliedCriteria = new Criteria(crit);
            }

            if (impliedCriteria != null) {
               if (baseCriteria == null) {
                  baseCriteria = impliedCriteria;
               } else {
                  baseCriteria = baseCriteria.and(impliedCriteria);
               }
            }
         }
      }

      it = tabPermission.getRows("AaaImpliedPermission", implied);
      List joins = new ArrayList();

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String impliedTableName = (String)row.get("IMPLIED_TABLE_NAME");
         String impliedByTableName = (String)row.get("IMPLIED_BY_TABLE_NAME");
         Column col = Column.getColumn("AaaImpliedTableColumn", "PERMISSION_ID");
         Column col1 = Column.getColumn("AaaImpliedTableColumn", "IMPLIED_TABLE_NAME");
         col.setType(-5);
         col1.setType(12);
         Iterator imIt = tabPermission.getRows("AaaImpliedTableColumn", new Criteria(col, permissionId, 0).and(new Criteria(col1, impliedTableName, 0)));
         Iterator imItCnt = tabPermission.getRows("AaaImpliedTableColumn", new Criteria(col, permissionId, 0).and(new Criteria(col1, impliedTableName, 0)));
         if (imIt == null || !imIt.hasNext()) {
            logger.log(Level.SEVERE, "critical error, no joins specified {0}", imIt);
         }

         int joinLength;
         for (joinLength = 0; imItCnt.hasNext(); joinLength++) {
            Row param = (Row)imItCnt.next();
         }

         logger.log(Level.FINEST, " Joins length is {0}", new Integer(joinLength));
         String[] impliedColumn = new String[joinLength];

         while (imIt.hasNext()) {
            Row param = (Row)imIt.next();
            String type = (String)param.get("COLUMN_NAME");
            Long order = (Long)param.get("COLUMN_ORDER");
            impliedColumn[order.intValue()] = type;
         }

         col = Column.getColumn("AaaImpliedByTableColumn", "PERMISSION_ID");
         col1 = Column.getColumn("AaaImpliedByTableColumn", "IMPLIED_TABLE_NAME");
         Column col2 = Column.getColumn("AaaImpliedByTableColumn", "IMPLIED_BY_TABLE_NAME");
         col.setType(-5);
         col1.setType(12);
         col2.setType(12);
         Iterator imByIt = tabPermission.getRows(
            "AaaImpliedByTableColumn",
            new Criteria(col, permissionId, 0).and(new Criteria(col1, impliedTableName, 0)).and(new Criteria(col2, impliedByTableName, 0))
         );
         Iterator imByItCnt = tabPermission.getRows(
            "AaaImpliedByTableColumn",
            new Criteria(col, permissionId, 0).and(new Criteria(col1, impliedTableName, 0)).and(new Criteria(col2, impliedByTableName, 0))
         );
         if (imByIt == null || !imByIt.hasNext()) {
            logger.log(Level.FINEST, " Critical Issue relation columns in Implied relation is Null/Empty {0}", imByIt);
         }

         int joinByLength;
         for (joinByLength = 0; imByItCnt.hasNext(); joinByLength++) {
            Row param = (Row)imByItCnt.next();
         }

         if (joinByLength != joinLength) {
            logger.log(
               Level.FINEST,
               " Critical Error Join Length are not equals ImByColn length {0} ImColn Length {1}",
               new Object[]{new Integer(joinByLength), new Integer(joinLength)}
            );
         }

         String[] impliedByColumn = new String[joinByLength];

         while (imByIt.hasNext()) {
            Row param = (Row)imByIt.next();
            String type = (String)param.get("COLUMN_NAME");
            Long order = (Long)param.get("COLUMN_ORDER");
            logger.log(Level.FINEST, " Array List  {0}", param);
            logger.log(Level.FINEST, " Array List {0} {1} ", new Object[]{type, order});
            impliedByColumn[order.intValue()] = type;
         }

         joins.add(new Join(impliedByTableName, impliedTableName, impliedByColumn, impliedColumn, 2));
         logger.log(Level.FINEST, " Adding Join {0}", joins);
      }

      if (baseCriteria == null) {
         new SelectQueryImpl(Table.getTable(tableName));
      }

      SelectQuery var33 = new SelectQueryImpl(Table.getTable(tableName));
      String sqTableName = null;
      if (inSq != null) {
         sqTableName = ((Table)inSq.getTableList().get(0)).getTableName();
      }

      joins = getJoinsRequired(var33, joins, baseCriteria, sqTableName, doTableList, accessType);
      constructJoins(var33, joins);
      var33.setCriteria(baseCriteria);
      logger.log(Level.FINE, "scoped query returned for permission id {0} is : {1}", new Object[]{permissionId, var33});
      return var33;
   }

   private static List modifyJoinsForAlias(List joins, HashMap map, String aliasCount) {
      List toReturn = new ArrayList();

      for (int i = 0; i < joins.size(); i++) {
         Join jo = (Join)joins.get(i);
         List tmp = modifyJoinWithTableAlias(jo, map, aliasCount);
         toReturn.addAll(tmp);
      }

      return toReturn;
   }

   private static List modifyJoinWithTableAlias(Join join, HashMap map, String aliasCount) {
      List toReturn = new ArrayList();
      logger.log(Level.FINEST, "modifyJoinWithTableAlias invoked for join : {0}", join);
      int columnNumber = join.getNumberOfColumns();
      String[] baseTableColumns = new String[columnNumber];
      String[] referencedTableColumns = new String[columnNumber];

      for (int i = 0; i < columnNumber; i++) {
         baseTableColumns[i] = join.getBaseTableColumn(i);
         referencedTableColumns[i] = join.getReferencedTableColumn(i);
      }

      String tableName = join.getBaseTableName();
      List aliasList = (List)map.get(tableName);
      String refTableName = join.getReferencedTableName();
      List raliasList = (List)map.get(refTableName);
      if (aliasList == null) {
         aliasList = new ArrayList();
         aliasList.add(tableName + "_" + aliasCount);
      }

      if (raliasList == null) {
         raliasList = new ArrayList();
         raliasList.add(refTableName + "_" + aliasCount);
      }

      logger.log(Level.FINEST, " Alias list returned is {0} For table {1}", new Object[]{aliasList, tableName});
      String tableAlias = (String)aliasList.get(0);
      String rtableAlias = (String)raliasList.get(0);
      toReturn.add(
         new Join(join.getBaseTableName(), join.getReferencedTableName(), baseTableColumns, referencedTableColumns, tableAlias, rtableAlias, join.getJoinType())
      );
      logger.log(Level.FINEST, "Joins returned is {0}", toReturn);
      return toReturn;
   }

   private static Criteria modifyCriteriaWithTableAlias(Criteria criteria, HashMap map, String aliasCount) {
      if (criteria == null) {
         return null;
      } else {
         logger.log(Level.FINE, "modify criteria with table alias invoked for criteria : {0} and alias count : {1}", new Object[]{criteria, aliasCount});
         String operator = criteria.getOperator();
         Criteria rightCriteria = criteria.getRightCriteria();
         Criteria leftCriteria = criteria.getLeftCriteria();
         Criteria returnedCriteria = null;
         logger.log(Level.FINEST, " Right Criteria passed further is {0} Operator is {1} ", new Object[]{rightCriteria, operator});
         if (rightCriteria != null) {
            returnedCriteria = modifyCriteriaWithTableAlias(rightCriteria, map, aliasCount);
            logger.log(Level.FINEST, " Returned Criteria is {0}", returnedCriteria);
         }

         logger.log(Level.FINEST, " Left Criteria being handled is {0}", leftCriteria);
         Criteria newCriteria = null;
         if (leftCriteria == null) {
            leftCriteria = criteria;
         }

         Column column = leftCriteria.getColumn();
         String tableName = column.getTableAlias();
         List aliasList = (List)map.get(tableName);
         logger.log(Level.FINEST, " Alias list returned is {0} For table {1}", new Object[]{aliasList, tableName});
         if (aliasList == null) {
            String tableAlias = tableName + "_" + aliasCount;
            Column newColumn = Column.getColumn(tableAlias, column.getColumnName(), column.getColumnAlias());
            newCriteria = new Criteria(newColumn, leftCriteria.getValue(), leftCriteria.getComparator());
            logger.log(Level.FINEST, " New table Alias appended criteria is {0}", newCriteria);
         } else {
            for (int i = 0; i < aliasList.size(); i++) {
               String tableAlias = (String)aliasList.get(i);
               Column newColumn = Column.getColumn(tableAlias, column.getColumnName(), column.getColumnAlias());
               if (newCriteria == null) {
                  newCriteria = new Criteria(newColumn, leftCriteria.getValue(), leftCriteria.getComparator());
               } else {
                  newCriteria = newCriteria.and(new Criteria(newColumn, leftCriteria.getValue(), leftCriteria.getComparator()));
               }
            }
         }

         if (returnedCriteria != null) {
            logger.log(Level.FINEST, "Operator value is {0}", operator.toUpperCase());
            if (operator.toUpperCase().trim().equals("AND")) {
               newCriteria = newCriteria.and(returnedCriteria);
            } else {
               newCriteria = newCriteria.or(returnedCriteria);
            }
         }

         logger.log(Level.FINE, "criteria after alias replacement is {0}", newCriteria);
         return newCriteria;
      }
   }

   private static String[] getMethodParams(Long perm_id, DataObject methPermission) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "In get method params for permission {0} ", perm_id);
      Column col = Column.getColumn("AaaMethodParams", "PERMISSION_ID");
      col.setType(-5);
      Criteria condition = new Criteria(col, perm_id, 0);
      Iterator it = methPermission.getRows("AaaMethodParams", condition);
      Iterator itCnt = methPermission.getRows("AaaMethodParams", condition);
      if (it != null && it.hasNext()) {
         int paramLength;
         for (paramLength = 0; itCnt.hasNext(); paramLength++) {
            itCnt.next();
         }

         String[] toReturn = new String[paramLength];
         logger.log(Level.FINEST, " Param Length count is {0} ", new Integer(paramLength));

         while (it.hasNext()) {
            Row param = (Row)it.next();
            String type = (String)param.get("PARAM_TYPE");
            Long order = (Long)param.get("PARAM_ORDER");
            toReturn[order.intValue()] = type;
         }

         return toReturn;
      } else {
         return new String[0];
      }
   }

   private static HashMap getTableAccessSPIs() throws DataAccessException {
      HashMap toReturn = new HashMap();
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaTableAccessSPI"));
      sq.addSelectColumn(Column.getColumn("AaaTableAccessSPI", "*"));
      DataObject dao = null;
      dao = BeanHelper.getCachedPersistenceBean().get(sq);
      Iterator it = dao.getRows("AaaTableAccessSPI");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String tableName = (String)row.get("TABLE_NAME");
         String modName = "AaaServer";
         String className = (String)row.get("CRITERIA_CLASS");
         TableAccessSPI critCon = null;

         try {
            logger.log(Level.FINEST, "Criteria Update class = {0}", className);
            Class updaterClass = Thread.currentThread().getContextClassLoader().loadClass(className);
            critCon = (TableAccessSPI)updaterClass.newInstance();
         } catch (Exception var10) {
            logger.log(Level.WARNING, "Error while loading TableAccessSPI ", (Throwable)var10);
         }

         if (critCon != null) {
            toReturn.put(tableName + modName, critCon);
         }
      }

      return toReturn;
   }

   private static List getAuthorizedRoles() {
      Credential cred = AuthUtil.getUserCredential();
      if (cred == null) {
         return null;
      } else {
         List roleNames = cred.getRoles();
         return roleNames != null && roleNames.size() != 0 ? roleNames : null;
      }
   }

   private static String getModuleNameForPermissionId(Long permissionId) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "GETMODULENAME FOR PERMISSION ID CALLED. IGNORED .... RETURN");
      return "AaaServer";
   }

   private static String getRoleModule(String roleName) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, "GETROLEMODULE CALLED . IGNORED - RETURN");
      return "AaaServer";
   }

   private static List getImpliedTables(Long permissionId, DataObject tabPermission) throws DataAccessException, RemoteException {
      logger.log(Level.FINEST, " Get implied tables for the permission {0}", permissionId);
      List perms = new ArrayList();
      Row condition = new Row("AaaImpliedPermission");
      condition.set("PERMISSION_ID", permissionId);
      Column col = Column.getColumn("AaaImpliedPermission", "PERMISSION_ID");
      col.setType(-5);
      Iterator it = tabPermission.getRows("AaaImpliedPermission", new Criteria(col, permissionId, 0));
      Row perm_row = null;

      while (it.hasNext()) {
         perm_row = (Row)it.next();
         perms.add(perm_row.get("IMPLIED_TABLE_NAME"));
      }

      logger.log(Level.FINEST, " Implied Permission list returned is {0}", perms);
      return perms;
   }

   private static List getTablePermission(String roleName, String type, DataObject tabPermission) throws DataAccessException, RemoteException {
      List toReturn = new ArrayList();
      logger.log(Level.FINEST, "getTablePermission invoked for role : {0} and accessType : {1}", new Object[]{roleName, type});

      try {
         Long roleId = (Long)AuthDBUtil.getObject("AaaRole", "ROLE_ID", "NAME", roleName);
         Column col = Column.getColumn("AaaAce", "ROLE_ID");
         col.setType(-5);
         Criteria condition = new Criteria(col, roleId, 0);
         Iterator ace = tabPermission.getRows("AaaAce", condition);

         while (ace.hasNext()) {
            Row ace_row = (Row)ace.next();
            Object perm_id = ace_row.get("PERMISSION_ID");
            Column tp_col = Column.getColumn("AaaTablePermission", "PERMISSION_ID");
            tp_col.setType(-5);
            condition = new Criteria(tp_col, perm_id, 0);
            Iterator tp = tabPermission.getRows("AaaTablePermission", condition);
            if (tp.hasNext()) {
               Row tp_row = (Row)tp.next();
               String accessType = (String)tp_row.get("ACCESS_TYPE");
               if (accessType.toUpperCase().indexOf(type) != -1) {
                  logger.log(Level.FINEST, "table permission satisfied is {0}", perm_id);
                  toReturn.add(tp_row);
               }
            }
         }

         logger.log(Level.FINEST, "table permission list statisfying the role {0} ", toReturn);
         return toReturn;
      } catch (DataAccessException var14) {
         logger.log(Level.FINE, " No permission for role {0} ", roleName);
         logger.log(Level.FINE, "", (Throwable)var14);
         return null;
      } catch (NoSuchElementException var15) {
         logger.log(Level.FINE, " No permission for role {0} ", roleName);
         logger.log(Level.FINE, "", (Throwable)var15);
         return null;
      }
   }

   public static void addTableCacheForUnModelledModules() throws Exception {
      logger.log(Level.FINEST, "addTableCacheForUnModelledModule called");
      String trustedRole = AuthorizationUtil.getTrustedRole("CoreContainer");
      HashMap moduleTableMap = new HashMap();
      Set allModules = new HashSet(MetaDataUtil.getAllModuleNames());
      DataObject moduleDO = DataAccess.get("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), "*", 2));
      Iterator modItr = moduleDO.getRows("Module");
      List moduleDbList = new ArrayList();
      String module = null;

      while (modItr.hasNext()) {
         module = (String)((Row)modItr.next()).get("MODULENAME");
         if (!moduleDbList.contains(module)) {
            moduleDbList.add(module);
         }
      }

      logger.log(Level.FINEST, "Module list obtained from DB is : {0}", moduleDbList);
      allModules.removeAll(moduleDbList);
      logger.log(Level.FINEST, "after removing the modules in db : {0}", allModules);

      for (String var14 : allModules) {
         DataDictionary dd = MetaDataUtil.getDataDictionary(var14);
         List tableDefnList = dd.getTableDefinitions();
         int size = tableDefnList.size();
         TableDefinition tableDefn = null;

         for (int j = 0; j < size; j++) {
            tableDefn = (TableDefinition)tableDefnList.get(j);
            moduleTableMap.put(tableDefn.getTableName(), trustedRole);
         }

         logger.log(Level.FINEST, "table cache for unmodelled module : {0} is : {1}", new Object[]{var14, moduleTableMap});
         tableToTrustedRoleMap.putAll(moduleTableMap);
         logger.log(Level.FINEST, "tableToTrustedRoleMap cache after add for unmodelled module : {0} is  : {1}", new Object[]{var14, tableToTrustedRoleMap});
      }
   }

   public static void updateTableCache(String module, boolean add) throws Exception {
      logger.log(Level.FINEST, "addTableCache called for module : {0}", module);
      List tablesInModule = new ArrayList();
      DataDictionary dd = MetaDataUtil.getDataDictionary(module);
      if (dd == null) {
         logger.log(Level.FINEST, "data dictionary does not exist for the module : {0}. Ignored", module);
      } else {
         List tableDefnList = dd.getTableDefinitions();
         int size = tableDefnList.size();
         TableDefinition tableDefn = null;

         for (int i = 0; i < size; i++) {
            tableDefn = (TableDefinition)tableDefnList.get(i);
            tablesInModule.add(tableDefn.getTableName());
         }

         logger.log(Level.FINEST, "Table list in module : {0} = {1}", new Object[]{module, tablesInModule});
         int totalTables = tablesInModule.size();
         if (add) {
            String trustedRole = AuthorizationUtil.getTrustedRole(module);
            if (trustedRole == null) {
               logger.log(Level.WARNING, "Trusted role obtained for module : {0} is null. Ignoring tables for updating table cache", module);
               return;
            }

            HashMap moduleTableMap = new HashMap();

            for (int i = 0; i < totalTables; i++) {
               moduleTableMap.put((String)tablesInModule.get(i), trustedRole);
            }

            logger.log(Level.FINEST, "table cache for module : {0} is : {1}", new Object[]{module, moduleTableMap});
            tableToTrustedRoleMap.putAll(moduleTableMap);
            logger.log(Level.FINEST, "tableToTrustedRoleMap cache after add for module : {0} is  : {1}", new Object[]{module, tableToTrustedRoleMap});
         } else {
            for (int i = 0; i < totalTables; i++) {
               tableToTrustedRoleMap.remove((String)tablesInModule.get(i));
            }
         }
      }
   }

   public static void removeTableCache(String module) {
      logger.log(Level.FINEST, "REMOVE TABLE CACHE CALLED FOR MODULE - {0}. IGNORED", module);
   }

   private static Criteria substituteDollarVariables(String criteriaSql, String tableName, String moduleName) {
      logger.log(Level.FINE, "substituting dollar variables for criteria : {0}", criteriaSql);
      Credential credential = AuthUtil.getUserCredential();
      if (credential != null) {
         if (criteriaSql.indexOf("$AAAUSER.USER_ID") != -1) {
            logger.log(Level.FINEST, "substituting {0} for $AAAUSER.USER_ID", credential.getUserId());
            criteriaSql = criteriaSql.replaceAll("[$]AAAUSER.USER_ID", String.valueOf(credential.getUserId()));
         }

         if (criteriaSql.indexOf("$AAALOGIN.LOGIN_ID") != -1) {
            logger.log(Level.FINEST, "substituting {0} for $AAALOGIN.LOGIN_ID", credential.getLoginId());
            criteriaSql = criteriaSql.replaceAll("[$]AAALOGIN.LOGIN_ID", String.valueOf(credential.getLoginId()));
         }

         if (criteriaSql.indexOf("$AAAACCOUNT.ACCOUNT_ID") != -1) {
            logger.log(Level.FINEST, "substituting {0} for $AAAACCOUNT.ACCOUNT_ID", credential.getAccountId());
            criteriaSql = criteriaSql.replaceAll("[$]AAAACCOUNT.ACCOUNT_ID", String.valueOf(credential.getAccountId()));
         }

         if (criteriaSql.indexOf("$AAALOGIN.NAME") != -1) {
            logger.log(Level.FINEST, "substituting {0} for $AAALOGIN.NAME", credential.getLoginName());
            criteriaSql = criteriaSql.replaceAll("[$]AAALOGIN.NAME", String.valueOf(credential.getLoginName()));
         }
      } else {
         logger.log(Level.SEVERE, "Credential object obtained is null, unable to replace aaa dollar variables");
      }

      logger.log(Level.FINE, "criteria after replacing aaa dollar variables : {0}", criteriaSql);
      Criteria criteria = null;

      try {
         criteria = new Criteria(criteriaSql);
         if (criteriaSql.indexOf("$") != -1) {
            HashMap tableaccessSPI = getTableAccessSPIs();
            String key = tableName + moduleName;
            TableAccessSPI spi = (TableAccessSPI)tableaccessSPI.get(key);
            if (spi != null) {
               criteria = spi.update(criteria);
            } else {
               criteria = null;
               logger.log(
                  Level.SEVERE,
                  "could not load TableAccessSPI class : {0} for table : {1} of module : {2}",
                  new Object[]{tableaccessSPI, tableName, moduleName}
               );
            }
         }
      } catch (DataAccessException var8) {
         logger.log(Level.SEVERE, "DataAccessException occured while trying to replace dollar variables : {0}", (Throwable)var8);
      }

      return criteria;
   }

   static {
      logger = Logger.getLogger(AuthorizationEngine.class.getName());
      simplePermTableList = new ArrayList();
      simplePermTableList.add("AaaService");
      simplePermTableList.add("AaaRole");
      simplePermTableList.add("AaaAce");
      simplePermTableList.add("AaaPermission");
      simplePermTableList.add("AaaTablePermission");
      simplePermTableList.add("AaaTableReadPermission");
      simplePermTableList.add("AaaTableUpdatePermission");
      simplePermTableList.add("AaaImpliedPermission");
      logger.log(Level.FINEST, "simplePermTableList initialized to : {0}", simplePermTableList);
   }
}
