package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.startup.process.InvokeClass;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONArray;

public class SingleExeProductStarter extends ProductStarter implements InvokeClass {
   private static boolean isSingleExe = false;
   private static boolean isFirstStart = false;

   @Override
   public void executeProgram(Properties addionalParams, String[] args) {
      String productGUID = addionalParams.getProperty("ProductGUID");
      String installationType = null;
      ProductDataProvider dataProvider = null;

      try {
         if (productGUID != null) {
            installationType = RegistryUtil.getRegValue(productGUID, "PRODUCT_INSTALL_TYPE");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in SingleExeProductStarter.executeProgram ::: " + var7);
      }

      isSingleExe = installationType != null && installationType.trim().equals("SINGLE_EXE");
      String initStartup = StartupUtil.getProductDetails("INIT_STARTUP_FINISHED");
      isFirstStart = !Boolean.parseBoolean(initStartup);
      if (isFirstStart) {
         StartupUtil.setProductDetails("INIT_STARTUP_FINISHED", "TRUE");
      }

      super.executeProgram(addionalParams, args);
   }

   @Override
   public void setServerRunningStatus() {
      if (isFirstStart) {
         String parentProductNames = StartupUtil.getProductDetails("PARENT_PRODUCT");
         boolean isParentIntegrated = parentProductNames != null && !new JSONArray(parentProductNames).isEmpty();
         this.isServerAlreadyRunning = !isSingleExe || isParentIntegrated;
      } else {
         this.isServerAlreadyRunning = true;
      }
   }
}
