package com.adventnet.customview.table;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.adapter.DataSourceException;
import com.adventnet.ds.adapter.MDSContext;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MDSTableModelCoreServiceProvider extends TableModelCoreServiceProvider {
   private DataSourceManager dsManager = null;
   private static Logger logger = Logger.getLogger(MDSTableModelCoreServiceProvider.class.getName());

   public MDSTableModelCoreServiceProvider() {
      this.queryPIDX = false;
      this.getMDSHandle();
   }

   private void getMDSHandle() {
      this.dsManager = DataSourceManager.getInstance();
   }

   @Override
   Object getContext() throws CustomViewException {
      try {
         return DataSourceManager.getContext();
      } catch (DataSourceException var2) {
         throw new CustomViewException(var2.getMessage(), var2);
      }
   }

   @Override
   DataSet execute(SelectQuery sql, Object dsCtxt) throws CustomViewException {
      DataSet ds = null;

      try {
         CustomViewRequest cvRequest = (CustomViewRequest)this.cvRequestThLocal.get();
         List dsList = (List)cvRequest.get("DATASOURCE_LIST");
         ds = this.dsManager.executeQuery((MDSContext)dsCtxt, sql, dsList);
         logger.log(Level.FINE, " MDSTableModelCoreServiceProvider: DataSet obtained is {0}", ds);
         return ds;
      } catch (DataSourceException var6) {
         CustomViewException exp = new CustomViewException(var6.getMessage());
         exp.initCause(var6);
         throw exp;
      }
   }

   @Override
   protected void cleanup(DataSet ds, Object dsCtxt) {
      try {
         super.cleanup(ds, null);
         MDSContext context = (MDSContext)dsCtxt;
         DataSourceManager.cleanUp(context);
      } catch (DataSourceException var7) {
         logger.log(Level.SEVERE, "Exception when cleaning up resources : ", (Throwable)var7);
      } finally {
         logger.log(Level.FINEST, " inside finally of cleanup in MDSTableModelCoreServiceProvider");
      }
   }

   @Override
   protected HashMap getTableAliasToPKColsMapping(SelectQuery selectQuery) throws CustomViewException {
      return new HashMap();
   }
}
