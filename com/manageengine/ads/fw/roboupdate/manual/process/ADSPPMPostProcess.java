package com.manageengine.ads.fw.roboupdate.manual.process;

import com.adventnet.tools.update.installer.InstallProgress;
import com.adventnet.tools.update.installer.UpdateManager;
import java.util.Hashtable;
import org.json.JSONObject;

public class ADSPPMPostProcess implements ADSPPMProcessInterface {
   private static long stTime;
   private double delayTime;
   public String header = "PostProcess";
   InstallProgress install = InstallProgress.getInstance();
   public static Hashtable ppmHash = UpdateManager.getProductStats();
   ADSPPMProcessHandler uiObj = ADSPPMProcessHandler.getInstance();

   public ADSPPMPostProcess() {
      this.delayTime = this.getTimeInterval();
      stTime = System.currentTimeMillis() + (long)this.delayTime;
   }

   @Override
   public void updateProgressBar(String status) {
      this.updateProgressBar(-1, status, null);
   }

   @Override
   public void updateProgressBar(int per, String status, String curHeader) {
      this.setHeader(curHeader);
      long diff = stTime - System.currentTimeMillis();
      double progress = 0.0;
      if (diff <= 0L) {
         progress = 90.0;
      } else {
         progress = (this.delayTime - diff) / this.delayTime * 100.0;
      }

      int percentage = per >= 0 && Integer.compare(per, (int)progress) > 0 ? per : (int)progress;
      this.uiObj.updateProgressBar(percentage, status, this.header);
   }

   @Override
   public void setHeader(String headstr) {
      if (headstr != null) {
         this.header = headstr;
      }
   }

   @Override
   public void init(int count) {
      this.uiObj.updateProgressBar(0, "", this.header);
   }

   @Override
   public void setCompleted() {
      this.uiObj.updateProgressBar(100, "", this.header + " Completed");
      this.uiObj.setStatus("POSTPROCESSSTATUS");
   }

   private double getTimeInterval() {
      double interval = 5000.0;

      try {
         interval = Double.parseDouble(new JSONObject(ppmHash.get("POSTPROCESS").toString()).optString("TIME_DELAY", null));
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return interval;
   }
}
