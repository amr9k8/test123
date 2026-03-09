package com.adventnet.authorization.interceptor;

import com.adventnet.authorization.AuthorizationEngine;
import com.adventnet.authorization.AuthorizationException;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DeleteUtil;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.interceptor.CreatePersistenceRequest;
import com.adventnet.persistence.interceptor.DeletePersistenceRequest;
import com.adventnet.persistence.interceptor.ModifyPersistenceRequest;
import com.adventnet.persistence.interceptor.PersistenceInterceptor;
import com.adventnet.persistence.interceptor.PersistenceRequest;
import com.adventnet.persistence.interceptor.RetrievePersistenceRequest;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Deprecated
public class AuthorizationInterceptor implements PersistenceInterceptor {
   PersistenceInterceptor nextPI = null;
   private List noAuthModuleList = null;
   private static Logger logger = Logger.getLogger(AuthorizationInterceptor.class.getName());
   private String beanName = null;

   public AuthorizationInterceptor() throws DataAccessException {
   }

   public String getInterceptorName() {
      return "AuthorizationInterceptor";
   }

   public void setBeanConfiguration(DataObject beanDO) {
   }

   public Object process(PersistenceRequest pRequest) throws DataAccessException {
      logger.log(Level.FINEST, "process persistence request invoked");
      RetrievePersistenceRequest rpRequest = null;
      CreatePersistenceRequest cpRequest = null;
      ModifyPersistenceRequest mpRequest = null;
      DeletePersistenceRequest dpRequest = null;
      String type = "VOID";
      Object retObj = null;
      if (!AuthorizationEngine.getFGAEnabled()) {
         logger.log(Level.FINEST, "Authorization is disabled in the System ");
         return this.nextPI.process(pRequest);
      } else {
         DataObject dao = DataAccess.constructDataObject();

         try {
            if (pRequest.getOperationType() == 603) {
               rpRequest = (RetrievePersistenceRequest)pRequest;
               SelectQuery sq = rpRequest.getQuery();
               AuthorizationEngine.scopeSelectQuery(sq);
            }

            if (pRequest.getOperationType() == 601) {
               type = "U";
               mpRequest = (ModifyPersistenceRequest)pRequest;
               dao = mpRequest.getDataObject();
               AuthorizationEngine.checkPermission(dao, type);
            }

            if (pRequest.getOperationType() == 600) {
               type = "C";
               cpRequest = (CreatePersistenceRequest)pRequest;
               dao = cpRequest.getDataObject();
            }

            if (pRequest.getOperationType() == 602) {
               dpRequest = (DeletePersistenceRequest)pRequest;
               Criteria delCriteria = dpRequest.getCriteria();
               OperationInfo delInfo = (OperationInfo)dpRequest.getContextInfo(delCriteria);
               if (delInfo == null) {
                  String tableName = this.getTableName(delCriteria);
                  delInfo = DeleteUtil.getDeleteInfo(tableName, delCriteria);
                  dpRequest.setContextInfo(delCriteria, delInfo);
               }

               logger.log(Level.FINEST, "deleteOperationInfo obtained is {0}", delInfo);
               dao = delInfo.getDataObject();
               type = "D";
               if (delInfo.getBulkTableNames() != null && delInfo.getTableNames().size() == delInfo.getBulkTableNames().size()) {
                  List delSQ = delInfo.getSelectQueries();
                  List bulkTables = delInfo.getBulkTableNames();

                  for (int i = 0; i < delSQ.size(); i++) {
                     try {
                        SelectQuery sq = (SelectQuery)delSQ.get(i);
                        List delTables = sq.getTableList();
                        AuthorizationEngine.authorizeDeleteOperation(delTables, sq);
                     } catch (Exception var17) {
                        logger.log(Level.SEVERE, "Exception occured while authorizing for delete operation ", (Throwable)var17);
                        throw new AuthorizationException(" Got Exception while processing request ", var17);
                     }
                  }
               } else {
                  SelectQuery sq = AuthorizationEngine.getScopeQueryForDO(delInfo, type);
                  logger.log(Level.FINE, "scoped query obtained for delinfo : {0}", sq);
                  if (sq != null) {
                     QueryUtil.syncForDataType(sq);
                  }
               }
            }
         } catch (Exception var18) {
            if (var18 instanceof AuthorizationException) {
               logger.log(Level.SEVERE, "Got Exception while processing request {0}", (Throwable)var18);
               throw new AuthorizationException(" Got Exception while processing request ", var18);
            }

            logger.log(Level.WARNING, "Problement while accessing persistence lite bean ", (Throwable)var18);
         }

         retObj = this.nextPI.process(pRequest);

         try {
            logger.log(Level.FINEST, "POST:FGAuthorizationInterceptor", "Authorize");
            if (pRequest.getOperationType() == 603) {
               return retObj;
            } else {
               if (pRequest.getOperationType() == 600) {
                  AuthorizationEngine.checkPermission(dao, type);
               }

               return retObj;
            }
         } catch (Exception var16) {
            logger.log(Level.SEVERE, " Exception occured while authorizing for add operation ", (Throwable)var16);
            throw new AuthorizationException(" Got Exception while processing request ", var16);
         }
      }
   }

   private static boolean containsAny(List one, List two) {
      Iterator it = one.iterator();

      while (it.hasNext()) {
         if (two.contains(it.next())) {
            return true;
         }
      }

      return false;
   }

   public void setNextInterceptor(PersistenceInterceptor nextPI) {
      this.nextPI = nextPI;
   }

   public void cleanup() {
   }

   private String getTableName(Criteria criteria) {
      while (criteria.getLeftCriteria() != null) {
         criteria = criteria.getLeftCriteria();
      }

      return criteria.getColumn().getTableAlias();
   }
}
