Audio Forge patch bundle

The previous patch archive contents are preserved. This bundle also includes
apply_updates.py, which applies the seven requested UI/performance updates.

Use:
1. Back up your Audio-Forge-main project.
2. Extract this ZIP into the project root (the folder containing android/).
3. Run: python3 apply_updates.py
4. Review the modified source files and build/test the app.

The updater does not build or install an APK. It checks for expected source
snippets and stops if your source revision differs. It is intended for the
Audio Forge revision represented by the supplied previous patch and the
code snippets in this conversation.
