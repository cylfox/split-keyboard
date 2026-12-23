# Contributing

Bug reports and pull requests are welcome.

## Report a bug

Open an [issue](https://github.com/cylfox/split-keyboard/issues/new/choose) with your device, its Android version, the app
you were typing in and what happened. Please do not include private text in screenshots.

## Change the code

1. Follow [Build](README.md#build) in the README.
2. Make your change, and run `bash test/run.sh` and `bash build.sh`.
3. Try it on a device if it touches typing, drawing or the settings screen, and say which device in the pull request.

A few things to keep to:

- **Plain Java and the Android framework only.** No libraries, no Kotlin, no Gradle.
- **No internet permission**, and nothing that records what is typed.
- **Typing must stay instant.** Do not wait for the app or allocate memory while a key is pressed.
- Touch, shift and layout logic goes in `Keys.java`, which uses no Android classes. Add a case to `test/KeysTest.java`
  when you change it.
- Text shown to people goes in both `res/values/strings.xml` and `res/values-es/strings.xml`.

For a new feature, please open an issue first. The keyboard is meant to stay small.

By contributing, you agree that your work is released under the [GPL-3.0](LICENSE).
