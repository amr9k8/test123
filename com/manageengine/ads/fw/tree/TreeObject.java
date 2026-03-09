package com.manageengine.ads.fw.tree;

import java.util.ArrayList;

public interface TreeObject {
   String getName();

   String getID();

   ArrayList getChildObjectList();

   boolean isLeaf();

   String getActionLink();

   String getImageIcon();

   String getGuid();
}
