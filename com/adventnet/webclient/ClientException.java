package com.adventnet.webclient;

import java.io.PrintStream;
import java.io.PrintWriter;

public class ClientException extends Exception {
   public Throwable rootCause;

   public ClientException() {
   }

   public ClientException(String message) {
      super(message);
   }

   public ClientException(String message, Throwable ex) {
      super(message);
      this.rootCause = ex;
   }

   public String getMessage() {
      return this.rootCause == null ? super.getMessage() : super.getMessage() + "; nested exception is: \n\t" + this.rootCause.toString();
   }

   public void printStackTrace(PrintStream ps) {
      if (this.rootCause == null) {
         super.printStackTrace(ps);
      } else {
         synchronized (ps) {
            ps.println(this);
            this.rootCause.printStackTrace(ps);
         }
      }
   }

   public void printStackTrace() {
      this.printStackTrace(System.err);
   }

   public void printStackTrace(PrintWriter pw) {
      if (this.rootCause == null) {
         super.printStackTrace(pw);
      } else {
         synchronized (pw) {
            pw.println(this);
            this.rootCause.printStackTrace(pw);
         }
      }
   }
}
