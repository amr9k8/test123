package com.manageengine.ads.fw.agent.installation;

public class CreateProcessHandler {
   private Boolean waitForComplete = true;
   private CreateProcess process;
   private String bufferSeparator = "\n";
   public Boolean redirectErrorStream = false;

   public CreateProcessHandler(String[] cmds) {
      this.process = new CreateProcess(cmds);
   }

   public CreateProcessHandler(String[] cmds, Boolean waitForComplete) {
      this.process = new CreateProcess(cmds);
      this.waitForComplete = waitForComplete;
   }

   public CreateProcessHandler(String[] cmds, Boolean waitForComplete, Boolean redirectErrorStream) {
      this.process = new CreateProcess(cmds);
      this.waitForComplete = waitForComplete;
      this.redirectErrorStream = redirectErrorStream;
   }

   public void setBufferSeparator(String separator) {
      this.bufferSeparator = separator;
   }

   public ProcessResponse execute() {
      this.process.setRedirectErrorStream(this.redirectErrorStream);
      this.process.setExitOnTimeout(false);
      this.process.setBufferSeparator(this.bufferSeparator);
      this.process.start();
      if (!this.waitForComplete) {
         return null;
      } else {
         while (!this.process.finished) {
            try {
               Thread.sleep(100L);
            } catch (InterruptedException var2) {
               var2.printStackTrace();
            }
         }

         return new ProcessResponse(this.process.getOutputStream(), this.process.getErrorStream(), this.process.getProcessStatus());
      }
   }
}
