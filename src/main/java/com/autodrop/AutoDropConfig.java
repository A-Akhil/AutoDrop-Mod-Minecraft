package com.autodrop;

import java.util.HashSet;
import java.util.Set;

public class AutoDropConfig {
    public boolean enabled = false;
    public Set<String> dropList = new HashSet<>();
    public DropTiming timing = DropTiming.IMMEDIATE;
    public boolean dropFullStack = true; // Default: drop entire stack
    public boolean showNotifications = true;
    public DropDirection direction = DropDirection.FRONT; // Default direction
    public boolean humanizerEnabled = false;
    public int humanizerDelayMs = 350;

    public enum DropTiming {
        IMMEDIATE,
        NEXT_TICK,
        DELAYED
    }
    
    public enum DropDirection {
        FRONT,
        BACK,
        LEFT,
        RIGHT
    }
}
