package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DeleteUtil;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.internal.Operation;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CorePersistenceInterceptor implements PersistenceInterceptor {
   private static final String CLASS_NAME = CorePersistenceInterceptor.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   PersistenceInterceptor nextPI = null;

   @Override
   public String getInterceptorName() {
      return "CorePersistenceInterceptor";
   }

   @Override
   public void setBeanConfiguration(DataObject beanDO) {
   }

   @Override
   public Object process(PersistenceRequest prequest) throws DataAccessException {
      OUT.entering(CLASS_NAME, "process", prequest);
      Object retObj = null;
      int operationType = prequest.getOperationType();
      if (operationType == 600) {
         CreatePersistenceRequest request = (CreatePersistenceRequest)prequest;
         DataObject dObj = request.getDataObject();
         InsertQueryImpl insertQuery = request.getInsertQuery();
         if (insertQuery != null) {
            OUT.log(Level.FINEST, "Insert Query: {0}", insertQuery);
            DataAccess.add(insertQuery);
         } else {
            OUT.log(Level.FINEST, "Adding object: {0}", dObj);
            retObj = DataAccess.add(dObj);
         }
      } else if (operationType == 601) {
         ModifyPersistenceRequest request = (ModifyPersistenceRequest)prequest;
         DataObject dObj = request.getDataObject();
         UpdateQuery updateQuery = request.getUpdateQuery();
         OUT.log(Level.FINEST, "Update Query: {0}", updateQuery);
         if (updateQuery != null) {
            retObj = DataAccess.update(updateQuery);
         } else {
            OUT.log(Level.FINEST, "Updating object: {0}", dObj);
            retObj = DataAccess.update(dObj);
         }
      } else if (operationType == 602) {
         DeletePersistenceRequest request = (DeletePersistenceRequest)prequest;
         DeleteQuery query = request.getQuery();
         if (query != null) {
            OperationInfo delInfo = (OperationInfo)request.getContextInfo(query);
            if (delInfo == null) {
               OUT.log(Level.FINEST, "Deleting: {0}", query);
               retObj = DataAccess.delete(query);
            } else {
               retObj = DeleteUtil.executeDelete(query);
               List criteriaList = Operation.getDeleteCriteriaList();

               for (int i = 0; i < criteriaList.size(); i++) {
                  Criteria delCriteria = (Criteria)criteriaList.get(i);
                  String tableName = this.getTableName(delCriteria);
                  DeleteUtil.executeDelete(tableName, delCriteria);
               }

               Operation.clearCriteriaList();
            }
         } else {
            Criteria criteria = request.getCriteria();
            OperationInfo delInfo = (OperationInfo)request.getContextInfo(criteria);
            if (delInfo == null) {
               OUT.log(Level.FINEST, "Deleting: {0}", criteria);
               DataAccess.delete(criteria);
            } else {
               List criteriaList = Operation.getDeleteCriteriaList();

               for (int i = 0; i < criteriaList.size(); i++) {
                  Criteria delCriteria = (Criteria)criteriaList.get(i);
                  String tableName = this.getTableName(delCriteria);
                  DeleteUtil.executeDelete(tableName, delCriteria);
               }

               Operation.clearCriteriaList();
            }
         }
      } else if (operationType == 603) {
         RetrievePersistenceRequest request = (RetrievePersistenceRequest)prequest;
         SelectQuery query = request.getQuery();
         Object[] values = request.getValues();
         OUT.log(Level.FINEST, "Retrieving: {0}", query);
         if (values == null) {
            retObj = DataAccess.get(query);
         } else {
            retObj = DataAccess.get(query, values);
         }
      }

      OUT.exiting(CLASS_NAME, "process", retObj);
      return retObj;
   }

   private String getTableName(Criteria criteria) {
      while (criteria.getLeftCriteria() != null) {
         criteria = criteria.getLeftCriteria();
      }

      return criteria.getColumn().getTableAlias();
   }

   @Override
   public void setNextInterceptor(PersistenceInterceptor pi) {
      this.nextPI = pi;
   }

   @Override
   public void cleanup() {
      System.out.println("Clean up not implemented in BasePersistenceInterceptor");
   }
}
