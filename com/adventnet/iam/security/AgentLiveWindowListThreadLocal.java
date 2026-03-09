package com.adventnet.iam.security;

import com.zoho.waf.agent.ratelimiter.Window;
import java.util.List;

public class AgentLiveWindowListThreadLocal {
   private List<Window> windows;
   private int throttleCreditScore;

   public AgentLiveWindowListThreadLocal(List<Window> windows, int throttleCreditScore) {
      this.windows = windows;
      this.throttleCreditScore = throttleCreditScore;
   }

   public List<Window> getWindowList() {
      return this.windows;
   }

   public int getThrottleCreditScore() {
      return this.throttleCreditScore;
   }
}
