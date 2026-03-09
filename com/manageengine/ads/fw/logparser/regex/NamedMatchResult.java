package com.manageengine.ads.fw.logparser.regex;

import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;

public interface NamedMatchResult extends MatchResult {
   List<String> orderedGroups();

   Map<String, String> namedGroups();

   String group(String var1);

   int start(String var1);

   int end(String var1);
}
