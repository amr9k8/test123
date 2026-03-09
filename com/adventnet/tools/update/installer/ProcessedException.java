package com.adventnet.tools.update.installer;

public class ProcessedException extends Exception {
   private Throwable th;

   public ProcessedException(String msgArg, Throwable thArg) {
      super(PureUtils.getCorrectErrorMsg(msgArg, thArg));
      this.th = thArg;
   }

   public ProcessedException(String msgArg, Throwable thArg, String fromArg) {
      super(PureUtils.getCorrectErrorMsg(msgArg, thArg, fromArg));
      this.th = thArg;
   }

   public ProcessedException(String msgArg) {
      super(msgArg);
      this.th = null;
   }

   public Throwable getOriginalException() {
      Throwable orig = this.th;

      while (orig instanceof ProcessedException) {
         orig = ((ProcessedException)orig).getOriginalException();
      }

      return orig;
   }
}
