📘 Project Documentation – Snappy Ruler Drawing App

📖 Overview

This project is a Jetpack Compose drawing app that allows users to:
	•	Draw freehand strokes (paths).
	•	Use geometry tools like a ruler, set square, protractor, and compass.
	•	Snap drawings to key points (grid, endpoints, midpoints, intersections, centers, angles).

It is built entirely in Kotlin using Jetpack Compose Canvas API.

⸻

🛠️ Tech Stack
	•	Language: Kotlin
	•	UI Framework: Jetpack Compose
	•	Graphics API: Compose Canvas, DrawScope, Path, Offset
	•	Math: Trigonometry (sin, cos, angles, distances)

⸻

📂 Key Components

1. Stroke Drawing
	•	Stroke data class: Holds list of points, stroke color, stroke width, and alpha.
	•	drawStroke function:
	•	Converts a list of points into a Path.
	•	Uses quadratic Bézier curves for smoother freehand drawing.
	•	Draws path with drawPath.

⸻

2. Geometry Tools

Ruler (drawRuler)
	•	Draws a straight blue line between two points.
	•	Adds measurement marks every 10px, with longer marks every 50px.

Set Square (drawSetSquare)
	•	Two variants:
	•	45-45-90 triangle
	•	30-60-90 triangle
	•	Drawn as a filled triangular path with a green outline.

Protractor (drawProtractor)
	•	Semi-circular arc.
	•	Angle markings every 10° with tick marks.

Compass (drawCompass)
	•	Circle drawn with red outline.
	•	Center point marked with a filled red dot.

⸻

3. Snap Indicators (drawSnapIndicator)
	•	Highlights important snap points while drawing.
	•	Color-coded by type:
	•	Grid → Gray
	•	Endpoint → Red
	•	Midpoint → Blue
	•	Intersection → Green
	•	Center → Magenta
	•	Angle → Yellow
	•	Built with Jetpack Compose Canvas.
	•	Each tool or stroke is drawn in a drawScope.
	•	Transparent colors (alpha) used for better visibility.
	•	Smooth stroke rendering with Bézier curves.

⸻

✅ Features Implemented
	•	Freehand stroke drawing.
	•	Geometry tools (Ruler, Set Square, Protractor, Compass).
	•	Snap points for precision drawing.
	•	Smooth rendering with quadratic Béziers.

⸻

🚀 Possible Improvements
	•	Pressure-sensitive strokes (variable width).
	•	Undo/redo support.
	•	Layer system for multiple drawings.
	•	Save as image (PNG/JPEG).
	•	Real-world measurement scaling (mm/cm).
