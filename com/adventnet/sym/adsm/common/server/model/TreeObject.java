package com.adventnet.sym.adsm.common.server.model;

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
