package com.manageengine.ads.fw.globalsearch;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;

public interface GlobalSearchInterface {
   JSONArray getGlobalSearchData(HttpServletRequest var1);

   JSONArray getNewFeatures(Long var1);
}
