package com.manageengine.ads.fw.agent.installation;

public class ProcessResponse {
   private String outputstream;
   private String errorstream;
   private int processStatus;

   public String getOutputstream() {
      return this.outputstream;
   }

   public String getErrorstream() {
      return this.errorstream;
   }

   public int getProcessStatus() {
      return this.processStatus;
   }

   public void setOutputstream(String outputstream) {
      this.outputstream = outputstream;
   }

   public void setErrorstream(String errorstream) {
      this.errorstream = errorstream;
   }

   public void setProcessStatus(int processStatus) {
      this.processStatus = processStatus;
   }

   public ProcessResponse(String outputstream, String errorstream, int processStatus) {
      this.errorstream = errorstream;
      this.outputstream = outputstream;
      this.processStatus = processStatus;
   }

   @Override
   public String toString() {
      return this.outputstream == null ? null : "Status:" + this.processStatus + "\nOutputStream:" + this.outputstream + "\nErrorstream:" + this.errorstream;
   }
}
