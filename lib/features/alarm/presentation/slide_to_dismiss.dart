import 'package:flutter/material.dart';

/// A pill-shaped "slide to dismiss" control. The thumb follows the finger and springs back
/// unless it is dragged (almost) to the end. TalkBack / switch users can simply activate it.
class SlideToDismiss extends StatefulWidget {
  const SlideToDismiss({super.key, required this.label, required this.onCompleted});

  final String label;
  final VoidCallback onCompleted;

  @override
  State<SlideToDismiss> createState() => _SlideToDismissState();
}

class _SlideToDismissState extends State<SlideToDismiss> with SingleTickerProviderStateMixin {
  static const double _height = 64;
  static const double _pad = 6;
  static const double _threshold = 0.85;

  late final AnimationController _back;
  double _drag = 0; // 0 = start, 1 = end
  double _from = 0;
  bool _done = false;

  @override
  void initState() {
    super.initState();
    _back = AnimationController(vsync: this, duration: const Duration(milliseconds: 220))
      ..addListener(() => setState(() => _drag = _from * (1 - Curves.easeOut.transform(_back.value))));
  }

  @override
  void dispose() {
    _back.dispose();
    super.dispose();
  }

  void _complete() {
    if (_done) return;
    _done = true;
    setState(() => _drag = 1);
    widget.onCompleted();
  }

  void _release() {
    if (_done) return;
    if (_drag >= _threshold) {
      _complete();
    } else {
      _from = _drag;
      _back.forward(from: 0);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return LayoutBuilder(builder: (context, c) {
      const thumb = _height - 2 * _pad;
      final travel = (c.maxWidth - thumb - 2 * _pad).clamp(1.0, double.infinity);
      return Semantics(
        button: true,
        label: widget.label,
        onTap: _complete,
        child: ExcludeSemantics(
          child: GestureDetector(
            behavior: HitTestBehavior.opaque,
            onHorizontalDragStart: (_) => _back.stop(),
            onHorizontalDragUpdate: (d) {
              if (_done) return;
              setState(() => _drag = (_drag + d.delta.dx / travel).clamp(0.0, 1.0));
            },
            onHorizontalDragEnd: (_) => _release(),
            onHorizontalDragCancel: _release,
            child: Container(
              height: _height,
              decoration: BoxDecoration(
                color: scheme.surfaceContainerHigh,
                borderRadius: BorderRadius.circular(_height / 2),
              ),
              child: Stack(
                alignment: Alignment.centerLeft,
                children: [
                  Positioned.fill(
                    child: Opacity(
                      opacity: (1 - _drag * 1.6).clamp(0.0, 1.0),
                      child: Padding(
                        padding: const EdgeInsets.only(left: thumb + _pad),
                        child: Row(mainAxisAlignment: MainAxisAlignment.center, children: [
                          Flexible(
                            child: Text(widget.label,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(color: scheme.onSurfaceVariant)),
                          ),
                          const SizedBox(width: 4),
                          Icon(Icons.keyboard_double_arrow_right_rounded, color: scheme.onSurfaceVariant),
                        ]),
                      ),
                    ),
                  ),
                  Positioned(
                    left: _pad + _drag * travel,
                    child: Container(
                      width: thumb,
                      height: thumb,
                      decoration: BoxDecoration(color: scheme.primary, shape: BoxShape.circle),
                      child: Icon(_drag >= _threshold ? Icons.check_rounded : Icons.alarm_off_rounded,
                          color: scheme.onPrimary),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      );
    });
  }
}
