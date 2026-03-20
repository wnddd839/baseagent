package com.baseagent.resilience.event;

/**
 * 弹性事件监听器接口
 * 用于监听弹性组件的事件
 */
@FunctionalInterface
public interface ResilienceEventListener {

    /**
     * 处理弹性事件
     * @param event 弹性事件
     */
    void onEvent(ResilienceEvent event);
}
