package com.adventnet.customview.service;

import com.adventnet.customview.CustomViewException;

public class ServiceException extends CustomViewException {
   public ServiceException(String msg, Throwable rootCause) {
      super(msg, rootCause);
   }

   public ServiceException(Throwable rootCause) {
      super(rootCause);
   }

   public ServiceException(String msg) {
      super(msg);
   }
}
