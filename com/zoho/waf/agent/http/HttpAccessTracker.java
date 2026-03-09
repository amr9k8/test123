package com.zoho.waf.agent.http;

import com.zoho.waf.api.http.HttpAPIFileUpload;

public interface HttpAccessTracker extends WAFStatusTracker {
   HttpAccessTracker DEFAULT_DUMMY_TRACKER = new DummyHttpAccessTracker();

   void trackFileUpload(HttpAPIFileUpload var1);
}
