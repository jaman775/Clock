import 'package:flutter/material.dart';

/// The app logo drawn in code (no image asset, so it adds nothing to the APK size).
/// Same geometry as docs/logo.svg and the launcher icon: dial, hands and two "ring" arcs.
class ClockLogo extends StatelessWidget {
  const ClockLogo({super.key, this.size = 28, this.color, this.accent = const Color(0xFFFFB020)});

  final double size;
  final Color? color;
  final Color accent;

  @override
  Widget build(BuildContext context) {
    return ExcludeSemantics(
      child: SizedBox.square(
        dimension: size,
        child: CustomPaint(painter: _LogoPainter(color ?? Theme.of(context).colorScheme.onSurface, accent)),
      ),
    );
  }
}

class _LogoPainter extends CustomPainter {
  const _LogoPainter(this.color, this.accent);

  final Color color;
  final Color accent;

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 108);
    canvas.translate(54, 54);
    canvas.scale(0.9);
    canvas.translate(-54, -54);

    Paint stroke(Color c, double w) => Paint()
      ..color = c
      ..style = PaintingStyle.stroke
      ..strokeWidth = w
      ..strokeCap = StrokeCap.round;

    final arcs = Path()
      ..moveTo(35.6, 27.8)
      ..arcToPoint(const Offset(25, 40.5), radius: const Radius.circular(32), clockwise: false)
      ..moveTo(72.4, 27.8)
      ..arcToPoint(const Offset(83, 40.5), radius: const Radius.circular(32));
    canvas.drawPath(arcs, stroke(accent, 4.5));
    canvas.drawCircle(const Offset(54, 56), 21, stroke(color, 6.5));
    final hands = stroke(color, 5);
    canvas.drawLine(const Offset(54, 56), const Offset(54, 43.5), hands);
    canvas.drawLine(const Offset(54, 56), const Offset(62.5, 61), hands);
    canvas.drawCircle(const Offset(54, 55.6), 3.6, Paint()..color = accent);
  }

  @override
  bool shouldRepaint(_LogoPainter old) => old.color != color || old.accent != accent;
}
