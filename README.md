# 神偷奶龙

[English](#english)

> 名字只是个梗，图个乐，不指任何人，也和同名的动画形象、影视作品无关。

一个很小的安卓库。有些应用未经许可使用了别人的代码，大家把它们的包名和说明提交到同一份名单，你的应用就能认出用户手机上有没有装。

- **识别**：手机上装了名单里的哪些应用。
- **卸载自己**：打开系统的卸载窗口，卸载的是**接入本库的应用自己**，不会去动别的应用。

不需要 Root，不联网，不记录，也不上传。

## 接入

把 `library` 作为模块加入工程，最低安卓 5.0。查看名单应用所需的 `<queries>` 和打开卸载窗口的权限已写在库里，会自动合并。

```java
new Thread(() -> {
    List<OriginCheck.Match> found = OriginCheck.scan(getApplicationContext());
    if (found.isEmpty()) return;
    OriginCheck.Match first = found.get(0);
    runOnUiThread(() -> {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
            .setTitle("发现名单中的应用")
            .setMessage(first.text + "\n\n" + first.packageName
                + "\n\n你可以卸载本应用。卸载会清除本应用的数据，请先备份。")
            .setPositiveButton("卸载本应用", (d, w) -> OriginCheck.uninstallSelf(this))
            .setNegativeButton("退出", (d, w) -> finish())
            .setCancelable(false)
            .show();
    });
}).start();
```

## 你必须引导用户

本库不显示任何界面。查到以后，请用弹窗、页面或其他清楚的方式告诉用户，再提供操作：

1. 说清发现了什么，以及为什么不能继续使用。
2. 说清要卸载的是**你的应用**，数据会丢失，请先备份。
3. 除了卸载，至少再给一个选择，比如“退出”。
4. 留下你的联系方式，方便误判的用户找你。
5. 在你的隐私说明里写明会检查名单中的应用。

不要跳过说明直接打开卸载窗口，也不要用 Root 静默卸载。装了名单里的应用，不代表用户本人做错了什么。

## 提交名单

编辑 `library/src/main/assets/origin-check/list.json`，按包名排序：

```json
{"package": "com.example.app", "text": "这个应用未经许可使用了他人的代码。", "text_en": "This app uses code from others without permission."}
```

`text_en` 可不写。然后运行 `python tools/check.py --write`，提交 Pull Request 并附上证据。只写事实，不写辱骂的话。证据不足的不收。

条目有误，请提交“申诉”Issue，核实后会改正或移除。

## 局限

只比对包名。对方改包名就认不出，包名相同也可能不是同一个应用。名单随库更新，你的应用升级本库后才会用上新名单。

---

## English

**神偷奶龙** (Shentou Nailong) is just a meme name. It points at nobody and has nothing to do with any character or film of a similar name.

A tiny Android library. People submit the package names of apps that use someone else's code without permission to one shared list, and your app can tell whether any of them is installed.

- **Detect** which listed apps are installed.
- **Uninstall itself**: opens the system uninstall window for **the app that includes this library**, never for another app.

No root, no network, nothing recorded or sent.

Add `library` as a module (Android 5.0+). Call `OriginCheck.scan(context)` off the main thread and `OriginCheck.uninstallSelf(activity)` after the user agreed; see the Java example above. The required `<queries>` and permission are merged automatically.

### You must guide the user

The library shows nothing itself. When something is found, use a dialog, a page or another clear way to:

1. say what was found and why the app cannot be used;
2. say that **your app** will be uninstalled and its data lost, so back up first;
3. offer at least one other choice, such as Exit;
4. leave a contact for mistakes;
5. mention the check in your privacy notice.

Never open the uninstall window without explaining first, and never uninstall silently with root. Having a listed app installed does not mean the user did anything wrong.

### Add an app

Edit `list.json`, run `python tools/check.py --write` and open a pull request with evidence. Facts only. Wrong entry? Open an Appeal issue.

### Limits

Only package names are compared: a renamed app is missed, and the same name may belong to a different app. The list is updated with the library.

## License

MIT
