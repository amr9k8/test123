package com.manageengine.ads.fw.roboupdate.manual.process;

import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSPPMFileCopyProcess implements ADSPPMProcessInterface {
   public String header;
   public int operationCount;
   public int iter = 0;
   public JSONObject jObj;
   private static Logger logger = Logger.getLogger("ADSLogger");
   ADSPPMProcessHandler uiObj = ADSPPMProcessHandler.getInstance();

   @Override
   public void setHeader(String headstr) {
      if (headstr != null) {
         this.header = headstr;
      }
   }

   @Override
   public void init(int count) {
      this.operationCount = count;
      this.uiObj.updateProgressBar(0, "", this.header);
   }

   @Override
   public void updateProgressBar(String status) {
      this.updateProgressBar(-1, status, null);
   }

   @Override
   public void updateProgressBar(int per, String status, String curHeader) {
      int curPer = this.iter / this.operationCount * 100;
      int percentage = per >= 0 && Integer.compare(per, curPer) > 0 ? per : ++this.iter / this.operationCount * 100;
      this.setHeader(curHeader);
      this.uiObj.updateProgressBar(percentage, status, this.header);
   }

   @Override
   public void setCompleted() {
      this.uiObj.updateProgressBar(100, "", this.header + " Completed");
      this.uiObj.setStatus(this.header + "STATUS");
   }
}
