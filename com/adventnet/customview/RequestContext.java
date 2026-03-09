package com.adventnet.customview;

import java.io.Serializable;

public class RequestContext implements Serializable, Cloneable {
   int sessionId;
   int requestId;

   public RequestContext(int sessionId, int requestId) {
      this.sessionId = sessionId;
      this.requestId = requestId;
   }

   public int getSessionId() {
      return this.sessionId;
   }

   public void setSessionId(int v) {
      this.sessionId = v;
   }

   public int getRequestId() {
      return this.requestId;
   }

   public void setRequestId(int v) {
      this.requestId = v;
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == null) {
         return false;
      } else if (this == obj) {
         return true;
      } else if (!(obj instanceof RequestContext)) {
         return false;
      } else {
         RequestContext toCheck = (RequestContext)obj;
         return this.requestId == toCheck.getRequestId() && this.sessionId == toCheck.sessionId;
      }
   }

   @Override
   public int hashCode() {
      return (this.requestId + "#" + this.sessionId).hashCode();
   }

   @Override
   public Object clone() {
      try {
         RequestContext requestContext = (RequestContext)super.clone();
         requestContext.requestId = this.requestId;
         requestContext.sessionId = this.sessionId;
         return requestContext;
      } catch (CloneNotSupportedException var3) {
         InternalError internalError = new InternalError("Could not clone RequestContext");
         internalError.initCause(var3);
         throw internalError;
      }
   }

   @Override
   public String toString() {
      return "RequestContext[" + this.requestId + "," + super.hashCode() + "]";
   }
}
