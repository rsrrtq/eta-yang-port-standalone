# 补丁说明

`eta-3.4.4-yang-port.patch` 是「官方 Eta 3.4.4 源码快照 → 本仓库 `source/`」的完整差异（二进制安全），包含第 04/05/06/08/09/17/19/22–23/26/27–29/30 层的已移植子集。

与 `source/` 相比，补丁不包含：官方快照中缺少的 `api27-build.log`（验收过程文件）、构建缓存与产物。

## 应用方式

在官方 Eta 3.4.4 源码根目录执行：

```bash
git apply --check /path/to/eta-3.4.4-yang-port.patch
git apply /path/to/eta-3.4.4-yang-port.patch
```

若目录不是 git 仓库或存在换行差异，可在 `git` 仓库中先 `git init` 并提交基线后再应用，或使用 `git apply --3way`（需对象库）或 `patch -p1`。

补丁只含已移植改动，不重放阳家的 31 层旧补丁，也不改变 Room schema 与构建身份。
