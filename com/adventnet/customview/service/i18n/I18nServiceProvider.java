package com.adventnet.customview.service.i18n;

import com.adventnet.customview.CVUtil;
import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.RequestContext;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.model.Model;
import com.adventnet.model.table.CVTableModelImpl;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class I18nServiceProvider implements ServiceProvider {
   private String serviceName = "DS_I18N_SERVICE";
   protected ServiceProvider sp = null;
   private static Logger logger = Logger.getLogger(I18nServiceProvider.class.getName());
   List requestContexts = new ArrayList();

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.sp = sp;
   }

   @Override
   public ViewData process(CustomViewRequest request) throws CustomViewException {
      logger.finer("Inside process of I18nServiceProvider");
      I18nServiceConfiguration i18nService = (I18nServiceConfiguration)request.getServiceConfiguration(this.serviceName);
      if (i18nService == null) {
         return this.sp.process(request);
      } else {
         SelectQuery firstSelect = request.getSelectQuery();
         if (firstSelect == null) {
            String cvName = request.getCustomViewConfigurationName();
            request.setCustomViewConfiguration(CVUtil.getDOForCVName(cvName));
            firstSelect = request.getSelectQuery();
         }

         I18nHandler handler = new I18nHandler(i18nService);
         RequestContext requestContext = request.getRequestContext();
         handler.setDSSortOrder(firstSelect);
         request.setSelectQuery(firstSelect);
         ViewData viewData = this.sp.process(request);
         Model model = viewData.getModel();
         if (model instanceof CVTableModelImpl) {
            logger.finer("I18nServiceProvider : model is an instance of CVTableModelImpl");
            CVTableModelImpl tableModel = (CVTableModelImpl)model;
            Map sortOrders = handler.getSortOrders(tableModel.getColumns());
            logger.log(Level.FINER, "I18nServiceProvider : sortOrders : {0}", sortOrders);
            tableModel.setSortOrders(sortOrders);
         }

         return viewData;
      }
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
   }

   @Override
   public void cleanup() {
      this.sp = null;
   }
}
