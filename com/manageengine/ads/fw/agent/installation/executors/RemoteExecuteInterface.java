package com.manageengine.ads.fw.agent.installation.executors;

import com.manageengine.ads.fw.agent.installation.ProcessResponse;
import java.util.HashMap;
import java.util.List;

public interface RemoteExecuteInterface {
   int executeCommand(String var1, String var2, String var3, String var4, boolean var5, HashMap var6);

   int sanitizeArgsAndExecuteCommand(String var1, String var2, String var3, String var4, List<String> var5, boolean var6, HashMap var7);

   int installMsi(String var1, String var2, String var3, String var4, boolean var5, HashMap var6);

   int copyThenExecute(String var1, String var2, String var3, String var4, boolean var5);

   int copyThenExecute(String var1, String var2, String var3, String var4, boolean var5, String var6, HashMap var7);

   int copyFileToWorkstation(String var1, String var2, String var3, String var4, String var5, boolean var6);

   ProcessResponse executeRemoteCommand(String var1, String var2, String var3, String var4, Boolean var5, Boolean var6) throws Exception;

   ProcessResponse sanitizeArgsAndExecuteRemoteCommand(String var1, String var2, String var3, String var4, List<String> var5, Boolean var6, Boolean var7) throws Exception;

   String getErrorMessage();

   String getOutputMessage();

   String constructRemoteCommand(HashMap var1);

   String getExecutorName();

   Long getExecutorID();

   Boolean isCompletedSuccessfully();

   Long getPriority();

   Boolean isAgentCopyActionRequired();
}
