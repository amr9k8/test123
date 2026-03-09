package com.adventnet.customview.service;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataObject;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SQTemplateValuesServiceProvider implements ServiceProvider {
   private ServiceProvider nextSP = null;
   private CustomViewManagerContext customViewManagerContext = null;
   private static final Logger out = Logger.getLogger(SQTemplateValuesServiceProvider.class.getName());

   @Override
   public void cleanup() {
      this.nextSP = null;
      this.customViewManagerContext = null;
   }

   @Override
   public String getServiceName() {
      return "SQTemplateValues";
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      SQTemplateValuesServiceConfiguration serviceConfiguration = (SQTemplateValuesServiceConfiguration)customViewRequest.getServiceConfiguration(
         "SQTemplateValues"
      );
      SelectQuery sq = customViewRequest.getSelectQuery();
      HashMap hashMap = null;
      DataObject dataObject = null;
      Object handler = null;
      Object handlerContext = null;
      out.log(Level.FINEST, "CustomViewRequest Template SelectQuery :: {0}", sq);
      if (serviceConfiguration != null) {
         try {
            out.log(Level.FINEST, "SQTemplateValues ServiceConfiguration found");
            Criteria replacedCriteria = null;
            hashMap = serviceConfiguration.getValuesFromHashMap();
            handler = serviceConfiguration.getHandler();
            handlerContext = serviceConfiguration.getHandlerContext();
            Criteria sqCriteria = sq.getCriteria();
            if (hashMap != null) {
               out.log(Level.FINEST, "hashMap    :: {0}", hashMap);
               if (sqCriteria != null) {
                  replacedCriteria = QueryUtil.getTemplateReplacedCriteria(sqCriteria, hashMap);
               }
            } else if (handler != null && sqCriteria != null) {
               replacedCriteria = QueryUtil.getTemplateReplacedCriteria(sqCriteria, handler, handlerContext);
            } else {
               dataObject = serviceConfiguration.getValuesFromDO();
               out.log(Level.FINEST, "DataObject :: {0}", dataObject);
               if (sqCriteria != null) {
                  replacedCriteria = QueryUtil.getTemplateReplacedCriteria(sqCriteria, dataObject);
               }
            }

            out.log(Level.FINEST, "Replaced Criteria :: {0}", replacedCriteria);
            sq.setCriteria(replacedCriteria);
         } catch (QueryConstructionException var10) {
            throw new IllegalArgumentException(
               "Exception occured while transforming the given Map values " + hashMap + " and DataObject " + dataObject + " to criteria"
            );
         }
      }

      return this.nextSP.process(customViewRequest);
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      this.customViewManagerContext = customViewManagerContext;
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.nextSP = sp;
   }
}
