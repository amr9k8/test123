package com.adventnet.customview.service;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultServerServiceProvider implements ServiceProvider {
   private static int instanceIdCounter = 0;
   private int instanceId;
   private static byte[] lockObj = new byte[0];
   private static final Logger OUT = Logger.getLogger(DefaultServerServiceProvider.class.getName());
   ServiceProvider nextSP = null;

   public DefaultServerServiceProvider() {
      synchronized (lockObj) {
         this.instanceId = instanceIdCounter++;
         OUT.log(Level.INFO, " Inside DefaultServerServiceProvider[{0}]", new Integer(this.instanceId));
      }
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.nextSP = sp;
   }

   @Override
   public String getServiceName() {
      return "DEFAULT_SERVER_SERVICE_PROVIDER";
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      OUT.log(Level.INFO, " DefaultServerServiceProvider[{0}] : Inside setCustomViewManagerContext", new Integer(this.instanceId));
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      OUT.log(Level.INFO, " DefaultServerServiceProvider[{0}] : Inside process", new Integer(this.instanceId));
      ViewData vd = new ViewData(customViewRequest.getCustomViewConfiguration(), null);
      vd.put("\n" + this.toString(), "I was created in thro DefaultServerServiceProvider[" + this.instanceId + "]");
      OUT.log(Level.INFO, " DefaultServerServiceProvider[{0}] : returning viewData", new Integer(this.instanceId));
      return vd;
   }

   @Override
   public void cleanup() {
      this.nextSP = null;
   }
}
