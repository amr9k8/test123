package com.adventnet.customview.service.segmentation;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.RequestContext;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.SelectQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableModelSegmentationProvider implements ServiceProvider {
   private String serviceName = "TableModelSegmentationProvider";
   ServiceProvider next = null;
   CustomViewManagerContext customViewManagerContext = null;
   private static Logger logger = Logger.getLogger(TableModelSegmentationProvider.class.getName());
   List requestContexts = new ArrayList();

   public TableModelSegmentationProvider() {
      logger.log(Level.FINEST, "Inside constructor of {0}", this);
   }

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      RequestContext requestContext = customViewRequest.getRequestContext();
      if (this.requestContexts.contains(requestContext)) {
         logger.log(Level.FINER, "Old {0} in Customviewrequest, not adding segmentation conditions.", requestContext);
      } else {
         logger.log(Level.FINER, "New {0} in CustomViewRequest, adding segmentation conditions.", requestContext);
         this.requestContexts.add(requestContext);
         SelectQuery cvQuery = customViewRequest.getSelectQuery();
         cvQuery = SegmentationUtil.segmentSelectQuery(cvQuery);
         customViewRequest.setSelectQuery(cvQuery);
         logger.log(Level.FINEST, "cvsConf.getSelectQuery = {0}", customViewRequest.getSelectQuery());
      }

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
      this.requestContexts = null;
   }
}
