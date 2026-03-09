package com.manageengine.ads.fw.common.api.rest.response;

import com.manageengine.ads.fw.common.exception.ADSErrorInterface;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.net.URL;
import org.json.JSONObject;

public class APIResponseError extends APIResponse {
   private ADSErrorInterface error;
   private Object detail;
   private ADSResourceBundle rb;
   private URL helpLink;

   public APIResponseError(ADSErrorInterface error) {
      this(error, null);
   }

   public APIResponseError(ADSException exception) {
      this(exception.getErrorObj(), exception.getDetailMessage());
   }

   public APIResponseError(ADSErrorInterface error, Object detail) {
      this.error = error;
      this.detail = detail;
      this.setAPIStatus(error);
      this.setContentType("application/json");
      this.setCharacterEncoding("UTF-8");

      try {
         this.rb = I18N.getInstance().getBundle();
      } catch (Exception var4) {
         this.rb = null;
      }
   }

   private void setAPIStatus(ADSErrorInterface error) {
      this.setStatus(error.getStatus());

      try {
         this.setHelpLink(ObjectFactory.getInstance().getRestAPIAdapterImpl().getHelpLink(error));
      } catch (Exception var3) {
         throw new ADSException("Error in getting help link", var3);
      }
   }

   private JSONObject getErrorObject() {
      JSONObject errorJSON = new JSONObject();
      errorJSON.put("code", this.error.getCode());
      errorJSON.put("title", this.rb.getString(this.error.getTitle()));
      if (this.error.getStatus() < 500 && this.detail != null) {
         errorJSON.put("detail", this.rb.getString(this.detail.toString()));
      }

      if (this.helpLink != null) {
         errorJSON.put("help", this.helpLink.toString());
      }

      return errorJSON;
   }

   public void setHelpLink(URL helpLink) {
      this.helpLink = helpLink;
   }

   @Override
   public String getContent() {
      JSONObject content = new JSONObject();
      content.put("error", this.getErrorObject());
      return content.toString();
   }
}
