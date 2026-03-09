package com.adventnet.mfw;

public interface VersionHandler {
   String getCurrentVersion();

   boolean isCompatible(String var1);

   long getCurrentBuildNumber();
}
