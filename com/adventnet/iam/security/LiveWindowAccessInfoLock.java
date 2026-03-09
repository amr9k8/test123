package com.adventnet.iam.security;

public class LiveWindowAccessInfoLock extends AccessInfoLock {
   public LiveWindowAccessInfoLock(ThrottlesRule violatedThrottlesRule, ThrottleRule violatedThrottle, long violatedTimeInMillis) {
      super(violatedThrottlesRule, violatedThrottle, violatedTimeInMillis);
   }
}
