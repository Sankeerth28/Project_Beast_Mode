"""Run with python -B tools/local_gpu_pipeline/production/test_contact_audit.py."""
import unittest
import numpy as np
from contact_audit import shaft_gap, status, nearest
from contact_ik import align, bend, quaternion
from verify import transform


class ContactTests(unittest.TestCase):
    def test_triangle_interior_and_tangent(self):
        # No vertex lies inside the shaft. The triangle face crosses its axis.
        tri = np.array([[0., -.05, -.05], [0., .05, -.05], [0., 0., .06]])
        faces = np.array([[0, 1, 2]])
        for offsets, expected in [([0., 0.], -14.), ([-0., -.064], 0.), ([0., -.07], 6.)]:
            self.assertAlmostEqual(expected, shaft_gap(tri, faces, offsets))
        self.assertEqual(status(0), "near")
        self.assertEqual(status(-1.99), "near")
        self.assertEqual(status(-2.01), "penetrating")
        self.assertEqual(status(3.01), "separated")

    def test_face_interior_is_closer_than_vertices(self):
        face = np.array([[0., 0., 0.], [1., 0., 0.], [0., 0., 1.]])
        point = np.array([[.2, .005, .3]])
        self.assertAlmostEqual(5., nearest(point, face, np.array([[0, 1, 2]])))

    def test_two_bone_lengths_and_rotation(self):
        a, b, c, target = np.array([[0., 0., 0.], [.5, .5, 0.], [1., 0., 0.], [1., 0., .3]])
        elbow = bend(a, b, c, target)
        self.assertAlmostEqual(np.linalg.norm(b-a), np.linalg.norm(elbow-a))
        self.assertAlmostEqual(np.linalg.norm(c-b), np.linalg.norm(target-elbow))
        rotation = transform({"rotation": quaternion(align(b-a, elbow-a))})
        np.testing.assert_allclose(rotation[:3, :3] @ (b-a), elbow-a, atol=1e-7)
        with self.assertRaises(ValueError):
            bend(a, b, c, 2*target)


if __name__ == "__main__":
    unittest.main()
