package com.adventnet.customview.service.i18n;

import com.adventnet.customview.service.ServiceConfiguration;
import java.util.ResourceBundle;

public class I18nServiceConfiguration implements ServiceConfiguration {
   private String serviceName = "DS_I18N_SERVICE";
   private transient ResourceBundle rb = null;

   public I18nServiceConfiguration(ResourceBundle rb) {
      this.rb = rb;
   }

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   public ResourceBundle getResourceBundle() {
      return this.rb;
   }

   public void setResourceBundle(ResourceBundle resBundle) {
      this.rb = resBundle;
   }
}
