package com.adventnet.customview;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RequestContextChecker {
   private static int instanceIdCounter = 0;
   private int instanceId;
   private static byte[] lockObj = new byte[0];
   private int sessionId;
   private static final long TWO_MINUTES = 120000L;
   private static final Logger OUT = Logger.getLogger(RequestContextChecker.class.getName());
   List requestContexts = new ArrayList();
   boolean started = false;
   private int requestID = 0;

   public RequestContextChecker() throws CustomViewException {
      synchronized (lockObj) {
         this.instanceId = instanceIdCounter++;
      }

      try {
         OUT.log(Level.FINER, " RequestContextChecker[{0}] Inside constructor...", new Integer(this.instanceId));
      } catch (Exception var3) {
         throw new CustomViewException(var3);
      }
   }

   public int getSessionID() {
      return this.sessionId;
   }

   public synchronized CustomViewRequest validate(CustomViewRequest customViewRequest) throws CustomViewException {
      if (!this.started) {
         this.started = true;
      }

      RequestContext requestContext = customViewRequest.getRequestContext();

      for (int i = this.requestContexts.size() - 1; i > -1; i--) {
         if (requestContext == this.requestContexts.get(i)) {
            customViewRequest.setNew(false);
            return customViewRequest;
         }
      }

      CustomViewRequest clonedCustomViewRequest = (CustomViewRequest)customViewRequest.clone();
      clonedCustomViewRequest.setRequestContext(this.generateNewRequestContext());
      clonedCustomViewRequest.setNew(true);
      return clonedCustomViewRequest;
   }

   private synchronized RequestContext generateNewRequestContext() {
      RequestContext requestContext = new RequestContext(this.sessionId, this.requestID++);
      this.requestContexts.add(requestContext);
      return requestContext;
   }

   public synchronized void cleanup() {
      try {
         if (this.started) {
            this.started = false;
         }
      } catch (Exception var2) {
         OUT.log(Level.INFO, "Exception during cleanup : {0}", (Throwable)var2);
      }
   }

   @Override
   public String toString() {
      return "<RequestContextChecker>" + this.requestContexts + "</RequestContextChecker>";
   }

   @Override
   public void finalize() {
      this.cleanup();
   }
}
