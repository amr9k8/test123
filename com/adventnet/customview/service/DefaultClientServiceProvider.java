package com.adventnet.customview.service;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultClientServiceProvider implements ServiceProvider {
   private static int instanceIdCounter = 0;
   private int instanceId;
   private static byte[] lockObj = new byte[0];
   private static final Logger OUT = Logger.getLogger(DefaultClientServiceProvider.class.getName());
   ServiceProvider nextSP = null;

   public DefaultClientServiceProvider() {
      synchronized (lockObj) {
         this.instanceId = instanceIdCounter++;
         OUT.log(Level.FINER, " Inside DefaultClientServiceProvider[{0}]", new Integer(this.instanceId));
      }
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.nextSP = sp;
   }

   @Override
   public String getServiceName() {
      return "DEFAULT_CLIENT_SERVICE_PROVIDER";
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      OUT.log(Level.FINER, " DefaultClientServiceProvider[{0}] : Inside setCustomViewManagerContext", new Integer(this.instanceId));
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      OUT.log(Level.FINER, " DefaultClientServiceProvider[{0}] : Inside process", new Integer(this.instanceId));
      ViewData toReturn = this.nextSP.process(customViewRequest);
      if (toReturn != null) {
         toReturn.put("\n" + this.toString(), "I passed thro DefaultClientServiceProvider[" + this.instanceId + "]");
      }

      OUT.log(Level.FINER, " DefaultClientServiceProvider[{0}] : returning viewData", new Integer(this.instanceId));
      return toReturn;
   }

   @Override
   public void cleanup() {
      this.nextSP = null;
   }
}
