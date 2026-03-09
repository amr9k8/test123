package com.manageengine.ads.fw.common.api;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.api.rest.annotation.RestAnnotationResolver;
import com.manageengine.ads.fw.common.exception.ADSErrorInterface;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DefaultRestAPIAdapterImpl implements RestAPIAdapter {
   private static final Logger LOGGER = Logger.getLogger(DefaultRestAPIAdapterImpl.class.getName());

   @Override
   public JSONObject getServletAPIClass() {
      JSONObject apiMapping = new JSONObject();

      try {
         SelectQuery selectQuery = RestAPIUtil.getADSProductAPIQuery();
         if (selectQuery != null) {
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            if (!dataObject.isEmpty()) {
               apiMapping = RestAPIUtil.initializeAPIsFromDO(dataObject);
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "DefaultRestAPIAdapterImpl :: getADSProductAPIs : exception - ", (Throwable)var4);
      }

      return apiMapping;
   }

   @Override
   public boolean isValidPathResource(String resource) {
      return false;
   }

   @Override
   public URL getHelpLink(ADSErrorInterface error) {
      return null;
   }

   @Override
   public RestAnnotationResolver getRestAnnotationResolver() {
      return null;
   }
}
