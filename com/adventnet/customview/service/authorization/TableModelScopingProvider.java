package com.adventnet.customview.service.authorization;

import com.adventnet.authorization.AuthorizationEngine;
import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.RequestContext;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.SelectQuery;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableModelScopingProvider implements ServiceProvider {
   private String serviceName = "TableModelScopingProvider";
   ServiceProvider next = null;
   CustomViewManagerContext customViewManagerContext = null;
   private static Logger logger = Logger.getLogger(TableModelScopingProvider.class.getName());

   public TableModelScopingProvider() {
      logger.log(Level.FINEST, "Inside constructor of {0}", this);
   }

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   protected void scopeSelectQuery(SelectQuery sq) throws Exception {
      AuthorizationEngine.scopeSelectQuery(sq);
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      RequestContext requestContext = customViewRequest.getRequestContext();
      logger.log(Level.FINER, "New {0} in CustomViewRequest, adding scoping conditions.", requestContext);
      SelectQuery cvQuery = customViewRequest.getSelectQuery();

      try {
         this.scopeSelectQuery(cvQuery);
      } catch (Exception var5) {
         throw new CustomViewException(var5);
      }

      customViewRequest.setSelectQuery(cvQuery);
      logger.log(Level.FINEST, "customViewRequest.getSelectQuery = {0}", customViewRequest.getSelectQuery());
      return this.next.process(customViewRequest);
   }

   @Override
   public void setNextServiceProvider(ServiceProvider serviceProvider) {
      this.next = serviceProvider;
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      this.customViewManagerContext = customViewManagerContext;
   }

   @Override
   public void cleanup() {
      this.customViewManagerContext = null;
      this.next = null;
   }
}
