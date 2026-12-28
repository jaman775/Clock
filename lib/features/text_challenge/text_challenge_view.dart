import 'package:flutter/material.dart';

import '../../core/l10n/app_strings.dart';
import 'text_challenge.dart';

/// Shows a sentence and an input field. [onSolved] is called only when every word matches
/// (capitalization and punctuation are ignored). A wrong attempt highlights the wrong words;
/// the alarm keeps ringing natively.
class TextChallengeView extends StatefulWidget {
  const TextChallengeView({super.key, required this.challenge, required this.onSolved});

  final TextChallenge challenge;
  final VoidCallback onSolved;

  @override
  State<TextChallengeView> createState() => _TextChallengeViewState();
}

class _TextChallengeViewState extends State<TextChallengeView> {
  final _controller = TextEditingController();
  ChallengeResult? _result;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  bool get _hasInput => _controller.text.trim().isNotEmpty;

  void _submit() {
    if (!_hasInput) return;
    final result = widget.challenge.check(_controller.text);
    if (result.passed) {
      widget.onSolved();
    } else {
      setState(() => _result = result);
    }
  }

  Widget _sentence(BuildContext context) {
    final theme = Theme.of(context);
    final style = theme.textTheme.titleLarge!.copyWith(height: 1.35);
    final result = _result;
    if (result == null) {
      return Text(widget.challenge.sentence, textAlign: TextAlign.center, style: style);
    }
    final bad = theme.colorScheme.error;
    return Text.rich(
      TextSpan(children: [
        for (final w in result.words) ...[
          TextSpan(
            text: w.expected,
            style: w.status == WordStatus.correct
                ? style.copyWith(color: Colors.greenAccent.shade400)
                : style.copyWith(
                    color: bad,
                    fontWeight: FontWeight.bold,
                    decoration: TextDecoration.underline,
                    decorationColor: bad,
                  ),
          ),
          TextSpan(text: ' ', style: style),
        ],
      ]),
      textAlign: TextAlign.center,
    );
  }

  Widget _progress(BuildContext context) {
    final theme = Theme.of(context);
    final live = widget.challenge.check(_controller.text);
    final total = live.words.length;
    final done = live.words.where((w) => w.status == WordStatus.correct).length;
    return Row(children: [
      Expanded(
        child: LinearProgressIndicator(
          value: total == 0 ? 0 : done / total,
          minHeight: 6,
          borderRadius: BorderRadius.circular(3),
        ),
      ),
      const SizedBox(width: 12),
      Text(context.tr('{done} / {total} words', {'done': done, 'total': total}),
          style: theme.textTheme.labelMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
    ]);
  }

  Widget _problems(BuildContext context, ChallengeResult result) {
    final scheme = Theme.of(context).colorScheme;
    final style = Theme.of(context).textTheme.bodyMedium?.copyWith(color: scheme.onErrorContainer);
    final lines = <String>[
      for (final w in result.words)
        if (w.status == WordStatus.wrong)
          context.tr('You typed "{typed}" but the word is "{word}"',
              {'typed': w.typed ?? '', 'word': normalizeWord(w.expected)})
        else if (w.status == WordStatus.missing)
          context.tr('Missing word: "{w}"', {'w': normalizeWord(w.expected)}),
      for (final e in result.extraWords) context.tr('Extra word: "{w}"', {'w': e}),
    ];
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(16)),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Semantics(
          liveRegion: true,
          child: Text(
            result.problemCount == 1
                ? context.tr('1 word needs fixing:')
                : context.tr('{n} words need fixing:', {'n': result.problemCount}),
            style: style?.copyWith(fontWeight: FontWeight.bold),
          ),
        ),
        for (final l in lines) Text('• $l', style: style),
      ]),
    );
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final result = _result;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          Icon(Icons.keyboard_alt_outlined, size: 20, color: scheme.primary),
          const SizedBox(width: 8),
          Flexible(
            child: Text(context.tr('Type this sentence to stop the alarm'),
                textAlign: TextAlign.center,
                style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w600)),
          ),
        ]),
        const SizedBox(height: 2),
        Text(context.tr('Capital letters and punctuation do not matter'),
            textAlign: TextAlign.center,
            style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        const SizedBox(height: 14),
        Semantics(
          label: context.tr('Sentence to type: {s}', {'s': widget.challenge.sentence}),
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHigh,
              borderRadius: BorderRadius.circular(18),
            ),
            child: ExcludeSemantics(child: _sentence(context)),
          ),
        ),
        const SizedBox(height: 14),
        _progress(context),
        const SizedBox(height: 14),
        TextField(
          controller: _controller,
          autocorrect: false,
          enableSuggestions: false,
          textCapitalization: TextCapitalization.none,
          textInputAction: TextInputAction.done,
          onSubmitted: (_) => _submit(),
          onChanged: (_) => setState(() => _result = null),
          decoration: InputDecoration(
            labelText: context.tr('Type the sentence here'),
            filled: true,
            fillColor: scheme.surfaceContainerLow,
            border: OutlineInputBorder(borderRadius: BorderRadius.circular(16)),
          ),
        ),
        if (result != null) ...[
          const SizedBox(height: 12),
          _problems(context, result),
        ],
        const SizedBox(height: 14),
        FilledButton(
          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(54)),
          onPressed: _hasInput ? _submit : null,
          child: Text(context.tr('Check')),
        ),
      ],
    );
  }
}
