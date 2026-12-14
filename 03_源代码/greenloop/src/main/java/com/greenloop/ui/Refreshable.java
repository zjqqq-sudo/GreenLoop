package com.greenloop.ui;

/** 内容面板的统一刷新入口：切换到该页时调用，保证展示的是最新数据。 */
public interface Refreshable {

    void refreshData();
}
