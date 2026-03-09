package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.adventnet.taskengine.TaskCompletionHandler;
import com.adventnet.taskengine.TaskContext;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class FileTamperDetectionTaskCompletionHandler implements TaskCompletionHandler {
   private Logger logger = Logger.getLogger("ADSLogger");

   public void onSuccess(TaskContext ctx) throws Exception {
      JSONObject fileTamperDetectionParamValues = FileTamperDetectionUtil.getFileTamperDetectionParamValue();
      if (fileTamperDetectionParamValues.optBoolean("SHUTDOWN_ACTION") && FileTamperDetectionUtil.isTamperedFilesPresent()) {
         if (HAHandler.isHAEnabled()) {
            CommonUtil.setProductParamValue("SHUTDOWN_FOS_SERVER", "true");
         }

         this.logger.log(Level.INFO, "FileTamperDetectionTaskCompletionHandler - Product Shutdown");
         System.setProperty("skipSingleShutdown", "true");
         WrapperManager.stop(1);
      }
   }

   public void onFailure(TaskContext ctx) throws Exception {
   }
}
