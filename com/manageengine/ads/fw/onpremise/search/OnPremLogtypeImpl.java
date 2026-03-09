package com.manageengine.ads.fw.onpremise.search;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.search.adapters.FieldAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogTypeCacheAdapter;
import com.manageengine.ads.fw.common.search.handlers.FieldSelectionHandler;
import com.manageengine.ads.fw.common.search.util.FieldSelectionUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OnPremLogtypeImpl implements LogTypeCacheAdapter {
   private Long userID = null;
   private FieldAdapter fieldImpl = null;
   private static JSONObject logTypeFieldDetails = null;
   private static final Logger LOGGER = Logger.getLogger(FieldSelectionHandler.class.getName());

   private FieldAdapter getFieldImpl() {
      try {
         if (this.fieldImpl == null) {
            this.fieldImpl = (FieldAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_FIELD_IMPL", true);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting fieldImpl : ", (Throwable)var2);
      }

      return this.fieldImpl;
   }

   private long getUserId() {
      try {
         if (this.userID == null) {
            this.userID = ObjectFactory.getInstance().getUserAdapter().getUserId();
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting UserId : ", (Throwable)var2);
      }

      return this.userID;
   }

   private void repopulate() {
      try {
         FieldAdapter fieldAdapter = this.getFieldImpl();
         if (fieldAdapter != null) {
            fieldAdapter.clearCache();
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while repopulating : ", (Throwable)var2);
      }
   }

   @Override
   public DataObject getWritableDataObject(SelectQuery selectQuery) throws Exception {
      return ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
   }

   @Override
   public DataObject getDataObject(SelectQuery selectQuery) throws Exception {
      return ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
   }

   @Override
   public DataObject update(DataObject dataObject) throws Exception {
      DataObject updatedDo = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(dataObject);
      this.repopulate();
      return updatedDo;
   }

   @Override
   public void update(UpdateQuery query) throws Exception {
      ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(query);
      this.repopulate();
   }

   @Override
   public void delete(Criteria criteria) throws Exception {
      ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().delete(criteria);
      this.repopulate();
   }

   @Override
   public JSONObject getLogTypeFieldDetails(DataObject logTypeFieldDO) throws Exception {
      if (logTypeFieldDetails == null) {
         logTypeFieldDetails = FieldSelectionUtil.getFormattedLogTypeVsFields(logTypeFieldDO);
      }

      return logTypeFieldDetails;
   }

   @Override
   public void setLogTypeFieldDetails(JSONObject logTypeFieldDetails) {
      OnPremLogtypeImpl.logTypeFieldDetails = logTypeFieldDetails;
   }

   public static void clearLogTypeFieldDetailsCache() {
      logTypeFieldDetails = null;
   }
}
